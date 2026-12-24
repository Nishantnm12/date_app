package com.conversationmarketplace.discovery;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.listenerprofiles.application.ListenerProfileService;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.presence.application.PresenceService;
import com.conversationmarketplace.reporting.application.ReportingService;
import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.training.application.TrainingService;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.verification.application.VerificationService;
import com.conversationmarketplace.verification.infrastructure.LocalDevKycProviderAdapter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M4DiscoveryIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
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
    @Autowired PresenceService presenceService;
    @Autowired ReportingService reportingService;
    @Autowired SafetyContract safetyContract;
    @Autowired RbacService rbacService;

    @Test
    void discoveryExclusionsRankingRepeatPreferenceBilateralBlockInstantMatchIdempotencyAndUnavailable() throws Exception {
        String customerPhone = "+919899999901";
        String listener1Phone = "+919899999902";
        String listener2Phone = "+919899999903";
        UUID customerId = createActiveUser(customerPhone);
        UUID listener1Id = createActiveUser(listener1Phone);
        UUID listener2Id = createActiveUser(listener2Phone);
        UUID reviewerId = createActiveUser("+919899999904");
        rbacService.grantRole(null, reviewerId, "MODERATOR", "Review");
        rbacService.grantRole(null, reviewerId, "ADMIN", "Ranking");

        String customerJwt = issueJwt(customerId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String reviewerJwt = issueJwt(reviewerId, AuthenticatedPrincipal.SCOPE_STAFF, true);

        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();

        // Missing intent/preferences fails cleanly
        mvc.perform(get("/api/v1/listeners")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INTENT_REQUIRED"));

        // Configure customer preferences
        mvc.perform(put("/api/v1/me/preferences")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"intentId\":\"" + intentId + "\",\"preferredStyleId\":\"" + styleId + "\",\"languageIds\":[\"" + langId + "\"]}"))
                .andExpect(status().isOk());

        // Approve both listeners and mark both online
        approveListener(listener1Id, reviewerId, "CalmListenerOne", 500L);
        approveListener(listener2Id, reviewerId, "CalmListenerTwo", 600L);
        presenceService.setAvailability(listener1Id, true);
        presenceService.setAvailability(listener2Id, true);

        // Mark listener2 as repeat preference -> listener2 outranks listener1
        mvc.perform(put("/api/v1/me/repeat-listeners/" + listener2Id)
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk());

        String listJson = mvc.perform(get("/api/v1/listeners")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].listenerId").value(listener2Id.toString()))
                .andExpect(jsonPath("$[0].ratePaisePerUnit").value(600))
                .andReturn().getResponse().getContentAsString();
        assertThat(listJson).doesNotContain(listener1Phone).doesNotContain(listener2Phone);

        // Bilateral block: listener2 blocks customer -> listener2 immediately excluded even though repeat!
        reportingService.blockUser(listener2Id, customerId);

        mvc.perform(get("/api/v1/listeners/" + listener2Id)
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/listeners")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].listenerId").value(listener1Id.toString()));

        // Instant match reserves listener1; idempotent replay returns same session; mismatched payload returns 409
        String match1Json = mvc.perform(post("/api/v1/instant-matches")
                        .header("Authorization", "Bearer " + customerJwt)
                        .header("Idempotency-Key", "match-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MATCHED"))
                .andExpect(jsonPath("$.matchedListener.listenerId").value(listener1Id.toString()))
                .andExpect(jsonPath("$.ratePaisePerUnit").value(500))
                .andReturn().getResponse().getContentAsString();
        JsonNode match1 = objectMapper.readTree(match1Json);

        String replayJson = mvc.perform(post("/api/v1/instant-matches")
                        .header("Authorization", "Bearer " + customerJwt)
                        .header("Idempotency-Key", "match-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(replayJson).get("reservedSessionId").asText())
                .isEqualTo(match1.get("reservedSessionId").asText());

        mvc.perform(post("/api/v1/instant-matches")
                        .header("Authorization", "Bearer " + customerJwt)
                        .header("Idempotency-Key", "match-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"intentId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // Second instant match finds no remaining eligible listener -> explicit UNAVAILABLE (distinct from 503)
        mvc.perform(post("/api/v1/instant-matches")
                        .header("Authorization", "Bearer " + customerJwt)
                        .header("Idempotency-Key", "match-key-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.matchedListener").doesNotExist());

        // Safety restriction excludes listener even if reservation released
        presenceService.releaseMatchReservation(listener1Id, UUID.fromString(match1.get("reservedSessionId").asText()));
        safetyContract.applyRestriction(reviewerId, listener1Id, RestrictionScope.CALL_SUSPENSION, null, "Hold");
        mvc.perform(get("/api/v1/listeners")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Admin ranking configuration versioning works with MFA
        mvc.perform(post("/api/v1/admin/ranking-configurations")
                        .header("Authorization", "Bearer " + reviewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":\"1.1\",\"intentWeight\":0.25,\"languageWeight\":0.25,\"styleWeight\":0.10,\"availabilityWeight\":0.10,\"reliabilityWeight\":0.10,\"qualityWeight\":0.10,\"repeatWeight\":0.10,\"reason\":\"Boost intent and language fit\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("1.1"));
    }

    private void approveListener(UUID listenerId, UUID reviewerId, String displayName, long ratePaise) {
        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();
        UUID appId = applicationService.createOrGetOpenApplication(
                listenerId, 26, displayName, "Empathetic peer listener.", avatarId,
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
        applicationService.decide(reviewerId, appId, true, ratePaise, "Approved");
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

    private String issueJwt(UUID userId, String scope, boolean mfaVerified) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(), scope, mfaVerified);
    }
}
