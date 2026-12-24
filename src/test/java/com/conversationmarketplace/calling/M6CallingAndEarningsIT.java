package com.conversationmarketplace.calling;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.calling.application.CallingService;
import com.conversationmarketplace.calling.contracts.CallSessionState;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.earnings.contracts.EarningsContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.listenerprofiles.application.ListenerProfileService;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.presence.application.PresenceService;
import com.conversationmarketplace.rtc.contracts.RtcContract;
import com.conversationmarketplace.rtc.infrastructure.LocalDevRtcProviderAdapter;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M6CallingAndEarningsIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired RbacService rbacService;
    @Autowired CatalogContract catalogContract;
    @Autowired ListenerApplicationService applicationService;
    @Autowired VerificationService verificationService;
    @Autowired LocalDevKycProviderAdapter devKycAdapter;
    @Autowired TrainingService trainingService;
    @Autowired ListenerProfileService listenerProfileService;
    @Autowired PresenceService presenceService;
    @Autowired LedgerContract ledgerContract;
    @Autowired CallingService callingService;
    @Autowired EarningsContract earningsContract;
    @Autowired RtcContract rtcContract;
    @Autowired LocalDevRtcProviderAdapter devRtcAdapter;

    @Test
    void fullCallingLifecycleConcurrencyExclusivityZeroChargeAndIdempotentSettlement() throws Exception {
        UUID approvalId = insertTemporaryPaymentApproval();
        UUID listenerId = null;
        try {
            UUID langId = catalogContract.listActiveLanguages().getFirst().id();
            UUID intentId = catalogContract.listActiveIntents().getFirst().id();
            UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();

            UUID reviewerId = createActiveUser("+919860000000");
            rbacService.grantRole(null, reviewerId, "MODERATOR", "M6 test");
            rbacService.grantRole(null, reviewerId, "ADMIN", "M6 test");

            UUID customer1Id = createActiveUser("+919860000001");
            UUID customer2Id = createActiveUser("+919860000002");
            listenerId = createActiveUser("+919860000003");
            approveListener(listenerId, reviewerId, "ListenerM6", 6000L);
            presenceService.setAvailability(listenerId, true);

            String cust1Jwt = issueJwt(customer1Id);
            String cust2Jwt = issueJwt(customer2Id);
            String listenerJwt = issueJwt(listenerId);

            // Top up customer1 ledger balance with 5000 paise
            UUID clearingAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);
            UUID cust1Acc = ledgerContract.getOrCreateUserAccount(
                    customer1Id, LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
            ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                    "TEST_TOPUP", customer1Id, "m6-topup-" + customer1Id, "INR", "Test balance",
                    List.of(
                            new LedgerContract.PostingLine(clearingAcc, EntrySide.DEBIT, 5000L),
                            new LedgerContract.PostingLine(cust1Acc, EntrySide.CREDIT, 5000L))));

            // 1. Both customers request valid rate quotes for listenerId
            JsonNode quote1 = createQuote(cust1Jwt, listenerId, intentId, langId, styleId, 400L);
            JsonNode quote2 = createQuote(cust2Jwt, listenerId, intentId, langId, styleId, 400L);
            UUID q1Id = UUID.fromString(quote1.get("quoteId").asText());
            UUID q2Id = UUID.fromString(quote2.get("quoteId").asText());
            assertThat(quote1.get("paisePerUnit").asLong()).isEqualTo(6000L);
            assertThat(quote1.get("unitMs").asInt()).isEqualTo(60_000);
            assertThat(quote1.get("authorizedLimitPaise").asLong()).isEqualTo(400L);

            // 2. Concurrent session creation race: only 1 customer may acquire listenerId
            AtomicInteger wins = new AtomicInteger();
            AtomicInteger conflicts = new AtomicInteger();
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<UUID> f1 = pool.submit(() -> attemptCreateSessionConcurrent(cust1Jwt, q1Id, "race-k1", ready, go, wins, conflicts));
                Future<UUID> f2 = pool.submit(() -> attemptCreateSessionConcurrent(cust2Jwt, q2Id, "race-k2", ready, go, wins, conflicts));
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                go.countDown();
                UUID winnerSessionA = f1.get(10, TimeUnit.SECONDS);
                UUID winnerSessionB = f2.get(10, TimeUnit.SECONDS);
                assertThat(wins.get()).isEqualTo(1);
                assertThat(conflicts.get()).isEqualTo(1);
                UUID firstSessionId = winnerSessionA != null ? winnerSessionA : winnerSessionB;
                String winnerCustJwt = winnerSessionA != null ? cust1Jwt : cust2Jwt;

                // Consumed quote cannot be reused
                mvc.perform(post("/api/v1/sessions")
                                .header("Authorization", "Bearer " + winnerCustJwt)
                                .header("Idempotency-Key", "reuse-consumed")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"quoteId\":\"" + (winnerSessionA != null ? q1Id : q2Id) + "\"}"))
                        .andExpect(status().isConflict());

                // 3. No RTC tokens allowed before ACCEPTED (while RINGING)
                mvc.perform(post("/api/v1/sessions/" + firstSessionId + "/rtc-tokens")
                                .header("Authorization", "Bearer " + winnerCustJwt))
                        .andExpect(status().isConflict())
                        .andExpect(jsonPath("$.code").value("RTC_TOKEN_NOT_ALLOWED_IN_STATE"));

                // 4. Cancel while RINGING -> zero charge, zero earnings, releases active_participants & reservation
                mvc.perform(post("/api/v1/sessions/" + firstSessionId + "/cancellation")
                                .header("Authorization", "Bearer " + winnerCustJwt))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.state").value("CANCELLED"));

                mvc.perform(get("/api/v1/sessions/" + firstSessionId + "/receipt")
                                .header("Authorization", "Bearer " + winnerCustJwt))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.billableMs").value(0))
                        .andExpect(jsonPath("$.chargePaise").value(0))
                        .andExpect(jsonPath("$.journalId").doesNotExist());

                assertThat(ledgerContract.getNetBalancePaise(cust1Acc)).isEqualTo(5000L);
                assertThat(earningsContract.getEarningsSummary(listenerId).grossPaise()).isZero();
            }

            // 5. Full connected paid session with reconnect gap and authorized ceiling cap
            // Customer1 rate=6000 paise/min, ceiling=400 paise.
            // Interval 1: 3000ms, Reconnect Gap: 2000ms (excluded), Interval 2: 3000ms -> 6000ms billable = 600 paise raw,
            // capped cleanly at authorizedLimitPaise = 400 paise (FR-PAY-006).
            presenceService.setAvailability(listenerId, true);
            JsonNode quotePaid = createQuote(cust1Jwt, listenerId, intentId, langId, styleId, 400L);
            String sessionJson = mvc.perform(post("/api/v1/sessions")
                            .header("Authorization", "Bearer " + cust1Jwt)
                            .header("Idempotency-Key", "paid-session-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quoteId\":\"" + quotePaid.get("quoteId").asText() + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.state").value("RINGING"))
                    .andReturn().getResponse().getContentAsString();
            UUID paidSessionId = UUID.fromString(objectMapper.readTree(sessionJson).get("id").asText());

            // Accept by listener -> CONNECTING + audio-only RTC room provisioned
            mvc.perform(post("/api/v1/sessions/" + paidSessionId + "/acceptance")
                            .header("Authorization", "Bearer " + listenerJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"expectedEpoch\":1}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("CONNECTING"));

            // Mint audio-only RTC tokens for both participants
            mvc.perform(post("/api/v1/sessions/" + paidSessionId + "/rtc-tokens")
                            .header("Authorization", "Bearer " + cust1Jwt))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.audioOnly").value(true))
                    .andExpect(jsonPath("$.videoAllowed").value(false))
                    .andExpect(jsonPath("$.recordingAllowed").value(false))
                    .andExpect(jsonPath("$.transcriptionAllowed").value(false));

            String tokenRes = mvc.perform(post("/api/v1/sessions/" + paidSessionId + "/rtc-tokens")
                            .header("Authorization", "Bearer " + listenerJwt))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            String providerRoomId = objectMapper.readTree(tokenRes).get("providerRoomId").asText();

            Instant base = Instant.now().minusSeconds(10);
            sendRtcWebhook("m6-join-c1", providerRoomId, customer1Id, "PARTICIPANT_JOINED", base);
            sendRtcWebhook("m6-join-l1", providerRoomId, listenerId, "PARTICIPANT_JOINED", base);

            // Only customer1 disconnects at base+3s -> ACTIVE -> RECONNECTING; interval 1 = 3000ms
            sendRtcWebhook("m6-left-c1", providerRoomId, customer1Id, "PARTICIPANT_LEFT", base.plusSeconds(3));
            // Rejoins at base+5s -> gap [3s, 5s] excluded; RECONNECTING -> ACTIVE
            sendRtcWebhook("m6-rejoin-c1", providerRoomId, customer1Id, "PARTICIPANT_JOINED", base.plusSeconds(5));
            // Both connected for 3000ms more until listener leaves at base+8s
            sendRtcWebhook("m6-left-l1", providerRoomId, listenerId, "PARTICIPANT_LEFT", base.plusSeconds(8));

            // Customer ends the session -> COMPLETED -> automatic settlement -> SETTLED
            mvc.perform(post("/api/v1/sessions/" + paidSessionId + "/termination")
                            .header("Authorization", "Bearer " + cust1Jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"USER_ENDED\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("COMPLETED"));

            // Idempotent re-settlement call creates zero duplicates
            earningsContract.settleSession(paidSessionId);

            // Receipt shows exact 6000ms billable time and ceiling-capped 400 paise charge
            mvc.perform(get("/api/v1/sessions/" + paidSessionId + "/receipt")
                            .header("Authorization", "Bearer " + cust1Jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sessionState").value("SETTLED"))
                    .andExpect(jsonPath("$.billableMs").value(6000))
                    .andExpect(jsonPath("$.chargePaise").value(400));

            // Customer balance debited by 400 paise (5000 - 400 = 4600); never negative
            assertThat(ledgerContract.getNetBalancePaise(cust1Acc)).isEqualTo(4600L);

            // Listener earnings: 400 * 70% = 280 paise, tax = 400 * 18% = 72 paise, platform = 48 paise
            UUID listenerAcc = ledgerContract.getOrCreateUserAccount(
                    listenerId, LedgerContract.CODE_LISTENER_PAYABLE, AccountType.LIABILITY, EntrySide.CREDIT);
            assertThat(ledgerContract.getNetBalancePaise(listenerAcc)).isEqualTo(280L);

            mvc.perform(get("/api/v1/me/listener-earnings")
                            .header("Authorization", "Bearer " + listenerJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].grossPaise").value(400))
                    .andExpect(jsonPath("$[0].netEarningPaise").value(280))
                    .andExpect(jsonPath("$[0].taxPaise").value(72))
                    .andExpect(jsonPath("$[0].platformFeePaise").value(48))
                    .andExpect(jsonPath("$[0].state").value("PENDING"));

            var summaryBefore = earningsContract.getEarningsSummary(listenerId);
            assertThat(summaryBefore.grossPaise()).isEqualTo(280L);
            assertThat(summaryBefore.pendingPaise()).isEqualTo(280L);
            assertThat(summaryBefore.availablePaise()).isZero();

            String earningsJson = mvc.perform(get("/api/v1/me/listener-earnings")
                            .header("Authorization", "Bearer " + listenerJwt))
                    .andReturn().getResponse().getContentAsString();
            UUID earningId = UUID.fromString(objectMapper.readTree(earningsJson).get(0).get("earningId").asText());
            earningsContract.releasePendingToAvailable(earningId, "m6-release-check");

            mvc.perform(get("/api/v1/me/listener-earnings/summary")
                            .header("Authorization", "Bearer " + listenerJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingPaise").value(0))
                    .andExpect(jsonPath("$.availablePaise").value(280));

            // Feedback can be submitted once after completion
            mvc.perform(post("/api/v1/sessions/" + paidSessionId + "/feedback")
                            .header("Authorization", "Bearer " + cust1Jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":5,\"comment\":\"Great conversation\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.rating").value(5));

            // Single ledger journal and single listener earning exist for paidSessionId
            Integer earningRows = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM platform.listener_earnings WHERE session_id = ?",
                    Integer.class, paidSessionId);
            assertThat(earningRows).isEqualTo(1);

            // 6. Expiry watchdog: future expired RINGING deadline clears session & active_participants
            presenceService.setAvailability(listenerId, true);
            JsonNode quoteExpire = createQuote(cust2Jwt, listenerId, intentId, langId, styleId, 400L);
            String expireJson = mvc.perform(post("/api/v1/sessions")
                            .header("Authorization", "Bearer " + cust2Jwt)
                            .header("Idempotency-Key", "expire-session-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quoteId\":\"" + quoteExpire.get("quoteId").asText() + "\"}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID expiringSessionId = UUID.fromString(objectMapper.readTree(expireJson).get("id").asText());

            int expiredCount = callingService.processExpiredDeadlines(Instant.now().plusSeconds(60));
            assertThat(expiredCount).isGreaterThanOrEqualTo(1);
            var expiredSession = callingService.getSession(customer2Id, expiringSessionId);
            assertThat(expiredSession.state()).isEqualTo(CallSessionState.EXPIRED);
            assertThat(expiredSession.settlementStatus()).isEqualTo("SETTLED");
            Integer activeLeft = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM platform.active_participants WHERE session_id = ?",
                    Integer.class, expiringSessionId);
            assertThat(activeLeft).isZero();
        } finally {
            if (listenerId != null) {
                presenceService.setAvailability(listenerId, false);
            }
            deleteTemporaryPaymentApproval(approvalId);
        }
    }

    private UUID attemptCreateSessionConcurrent(
            String jwt,
            UUID quoteId,
            String idempotencyKey,
            CountDownLatch ready,
            CountDownLatch go,
            AtomicInteger wins,
            AtomicInteger conflicts) throws Exception {
        ready.countDown();
        go.await(5, TimeUnit.SECONDS);
        var res = mvc.perform(post("/api/v1/sessions")
                        .header("Authorization", "Bearer " + jwt)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":\"" + quoteId + "\"}"))
                .andReturn().getResponse();
        if (res.getStatus() == 201) {
            wins.incrementAndGet();
            return UUID.fromString(objectMapper.readTree(res.getContentAsString()).get("id").asText());
        }
        assertThat(res.getStatus()).isEqualTo(409);
        conflicts.incrementAndGet();
        return null;
    }

    private JsonNode createQuote(
            String jwt, UUID listenerId, UUID intentId, UUID langId, UUID styleId, long ceilingPaise) throws Exception {
        String body = String.format(
                "{\"listenerId\":\"%s\",\"intentId\":\"%s\",\"languageId\":\"%s\",\"styleId\":\"%s\",\"authorizedCeilingPaise\":%d}",
                listenerId, intentId, langId, styleId, ceilingPaise);
        String json = mvc.perform(post("/api/v1/session-quotes")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json);
    }

    private void sendRtcWebhook(
            String eventId, String providerRoomId, UUID userId, String eventType, Instant occurredAt) throws Exception {
        String body = String.format(
                "{\"eventId\":\"%s\",\"providerRoomId\":\"%s\",\"roomEpoch\":1,\"userId\":\"%s\",\"connectionEpoch\":1,\"eventType\":\"%s\",\"occurredAt\":\"%s\"}",
                eventId, providerRoomId, userId, eventType, occurredAt);
        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", devRtcAdapter.sign(body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"));
    }

    private UUID insertTemporaryPaymentApproval() throws Exception {
        UUID approvalId = UUID.randomUUID();
        try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
             var ps = conn.prepareStatement("INSERT INTO platform.compliance_approvals (id, scope, version, evidence_ref, effective_at, active) VALUES (?, ?, '1.0', 'm6-test', ?, true)")) {
            ps.setObject(1, approvalId);
            ps.setString(2, PaymentComplianceGate.SCOPE_PAYMENT_COLLECTION);
            ps.setTimestamp(3, Timestamp.from(Instant.now().minusSeconds(10)));
            ps.executeUpdate();
        }
        return approvalId;
    }

    private void deleteTemporaryPaymentApproval(UUID approvalId) throws Exception {
        try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
             var ps = conn.prepareStatement("DELETE FROM platform.compliance_approvals WHERE id = ?")) {
            ps.setObject(1, approvalId);
            ps.executeUpdate();
        }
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

    private String issueJwt(UUID userId) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(
                userId, session.getId(), refreshed.eligibilityVersion(), AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
    }
}
