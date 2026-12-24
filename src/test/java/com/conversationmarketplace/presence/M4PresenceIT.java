package com.conversationmarketplace.presence;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.listenerprofiles.application.ListenerProfileService;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.presence.contracts.PresenceContract;
import com.conversationmarketplace.presence.infrastructure.RedisPresenceStore;
import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.training.application.TrainingService;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.verification.application.VerificationService;
import com.conversationmarketplace.verification.infrastructure.LocalDevKycProviderAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M4PresenceIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired CatalogContract catalogContract;
    @Autowired ListenerApplicationService applicationService;
    @Autowired VerificationService verificationService;
    @Autowired LocalDevKycProviderAdapter devKycAdapter;
    @Autowired TrainingService trainingService;
    @Autowired ListenerProfileService listenerProfileService;
    @Autowired RbacService rbacService;
    @Autowired PresenceContract presenceContract;
    @Autowired RedisPresenceStore redisPresenceStore;
    @Autowired SafetyContract safetyContract;

    @Test
    void availabilityRequiresApprovalRedisFlushInvalidatesAndConcurrentReservationsAllowOnlyOneWinner() throws Exception {
        UUID unapprovedUserId = createActiveUser("+919888888801");
        UUID listenerId = createActiveUser("+919888888802");
        UUID reviewerId = createActiveUser("+919888888803");
        rbacService.grantRole(null, reviewerId, "MODERATOR", "Review listener");

        String unapprovedJwt = issueJwt(unapprovedUserId);
        String listenerJwt = issueJwt(listenerId);

        // Unapproved user cannot go available
        mvc.perform(put("/api/v1/me/listener-availability")
                        .header("Authorization", "Bearer " + unapprovedJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LISTENER_APPROVAL_REQUIRED"));

        approveListener(listenerId, reviewerId);
        String approvedListenerJwt = issueJwt(listenerId);

        // Scheduling slots does not mark listener online
        mvc.perform(post("/api/v1/me/availability-slots")
                        .header("Authorization", "Bearer " + approvedListenerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"" + Instant.now().plusSeconds(600) + "\",\"endsAt\":\"" + Instant.now().plusSeconds(3600) + "\",\"timeZone\":\"Asia/Kolkata\"}"))
                .andExpect(status().isCreated());
        assertThat(presenceContract.isOnlineAndEligible(listenerId, Instant.now())).isFalse();

        // Going available marks online in DB + Redis
        mvc.perform(put("/api/v1/me/listener-availability")
                        .header("Authorization", "Bearer " + approvedListenerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableIntent").value(true))
                .andExpect(jsonPath("$.onlineInRedis").value(true));
        assertThat(presenceContract.isOnlineAndEligible(listenerId, Instant.now())).isTrue();

        // Redis eviction/loss immediately makes listener offline without DB mutation
        redisPresenceStore.markOffline(listenerId);
        assertThat(presenceContract.isOnlineAndEligible(listenerId, Instant.now())).isFalse();

        // Heartbeat restores online presence
        mvc.perform(post("/api/v1/me/listener-presence/heartbeat")
                        .header("Authorization", "Bearer " + approvedListenerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onlineInRedis").value(true));
        assertThat(presenceContract.isOnlineAndEligible(listenerId, Instant.now())).isTrue();

        // Concurrent two-replica reservation race: 8 contenders, exactly 1 winner!
        int contenders = 8;
        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            UUID sessionId = UUID.randomUUID();
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return presenceContract.tryReserveForMatch(listenerId, sessionId, Duration.ofSeconds(30), Instant.now());
            }));
        }
        ready.await(5, TimeUnit.SECONDS);
        go.countDown();
        int winners = 0;
        for (Future<Boolean> f : futures) {
            if (Boolean.TRUE.equals(f.get(5, TimeUnit.SECONDS))) {
                winners++;
            }
        }
        pool.shutdown();
        assertThat(winners).isEqualTo(1);
        assertThat(presenceContract.isOnlineAndEligible(listenerId, Instant.now())).isFalse();

        // Safety restriction immediately excludes listener
        safetyContract.applyRestriction(reviewerId, listenerId, RestrictionScope.CALL_SUSPENSION, null, "Hold");
        mvc.perform(put("/api/v1/me/listener-availability")
                        .header("Authorization", "Bearer " + approvedListenerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SAFETY_RESTRICTION_ACTIVE"));
    }

    private void approveListener(UUID listenerId, UUID reviewerId) {
        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();
        UUID appId = applicationService.createOrGetOpenApplication(
                listenerId, 26, "PresenceListener", "Empathetic listener profile.", avatarId,
                "Evenings", List.of(langId), List.of(), List.of(intentId), List.of(styleId), List.of()).id();

        var kyc = verificationService.initiateVerification(listenerId, appId, "dev-kyc");
        String body = "{\"providerReference\":\"" + kyc.providerReference() + "\",\"status\":\"VERIFIED\",\"ageOver18\":true,\"expiresAt\":\"" + Instant.now().plusSeconds(3600) + "\"}";
        verificationService.processWebhook("dev-kyc", devKycAdapter.sign(body), body);

        for (var m : trainingService.listModulesForApplication(listenerId, appId)) {
            trainingService.completeModule(listenerId, appId, m.id());
            for (var a : m.assessments()) {
                var attempt = trainingService.startAssessmentAttempt(listenerId, appId, a.id());
                var q1 = attempt.questions().get(0);
                var q2 = attempt.questions().get(1);
                trainingService.submitAttempt(listenerId, attempt.id(), List.of(
                        new TrainingService.AnswerSubmission(q1.id(), q1.options().get(1).id()),
                        new TrainingService.AnswerSubmission(q2.id(), q2.options().get(0).id())));
            }
        }
        var auth = listenerProfileService.authorizeVoiceUpload(listenerId, appId, "audio/mpeg");
        var asset = listenerProfileService.registerVoiceAsset(
                listenerId, appId, auth.objectKey(), "audio/mpeg", 102400L, 20, "sha256:ok");
        listenerProfileService.moderateVoiceAsset(reviewerId, appId, asset.id(), true, "Approved voice");
        applicationService.submit(listenerId, appId);
        applicationService.decide(reviewerId, appId, true, 500L, "Approved");
    }

    private UUID createActiveUser(String phone) {
        var user = userAccountService.findOrCreateOnboardingUser(phone);
        onboardingService.attestAdult(user.id(), true);
        onboardingService.acceptConsents(user.id(), List.of(
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.TERMS, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.PRIVACY, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.COMMUNITY_GUIDELINES, "1.0")));
        onboardingService.completeOnboarding(user.id());
        return user.id();
    }

    private String issueJwt(UUID userId) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
    }
}
