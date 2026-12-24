package com.conversationmarketplace.payouts;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.earnings.application.SettlementService;
import com.conversationmarketplace.earnings.contracts.EarningsContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.listenerprofiles.application.ListenerProfileService;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.payments.contracts.PaymentProviderPort;
import com.conversationmarketplace.payouts.contracts.PayoutProviderPort;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.presence.application.PresenceService;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(M7FinanceOpsIT.M7ProviderConfig.class)
class M7FinanceOpsIT extends IntegrationTestSupport {
    static final AtomicReference<PaymentProviderPort.RefundProviderStatus> NEXT_REFUND_OUTCOME =
            new AtomicReference<>(PaymentProviderPort.RefundProviderStatus.SUCCEEDED);
    static final AtomicReference<PayoutProviderPort.PayoutTransferStatus> NEXT_PAYOUT_OUTCOME =
            new AtomicReference<>(PayoutProviderPort.PayoutTransferStatus.UNKNOWN);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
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
    @Autowired EarningsContract earningsContract;
    @Autowired SettlementService settlementService;
    @Autowired LocalDevRtcProviderAdapter devRtcAdapter;

    @TestConfiguration
    static class M7ProviderConfig {
        @Bean
        PaymentProviderPort m7PaymentGateway() {
            return new PaymentProviderPort() {
                @Override public String providerName() { return "m7-gateway"; }
                @Override public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
                    return "valid-m7-pay-sig".equals(signatureHeader);
                }
                @Override public ProviderOrderResult createOrder(UUID userId, UUID paymentId, long amountPaise, String currency, String idempotencyKey) {
                    return new ProviderOrderResult("m7_pg_" + paymentId);
                }
                @Override public ProviderRefundResult createRefund(
                        UUID paymentId, String providerPaymentRef, UUID refundId,
                        long amountPaise, String currency, String idempotencyKey) {
                    return new ProviderRefundResult(NEXT_REFUND_OUTCOME.get(), "m7_rf_" + refundId);
                }
            };
        }

        @Bean
        PayoutProviderPort m7PayoutProvider() {
            return new PayoutProviderPort() {
                @Override public String providerName() { return "m7-payout"; }
                @Override public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
                    return "valid-m7-payout-sig".equals(signatureHeader);
                }
                @Override public BeneficiaryVerificationResult verifyBeneficiary(
                        UUID listenerId, UUID beneficiaryId, String accountTypeHint, String destinationInput, String idempotencyKey) {
                    return new BeneficiaryVerificationResult("tok_" + beneficiaryId, "****6789", true, true, true);
                }
                @Override public PayoutTransferResult initiateTransfer(
                        UUID payoutId, String destinationToken, long amountPaise, String currency, String idempotencyKey) {
                    PayoutTransferStatus status = NEXT_PAYOUT_OUTCOME.get();
                    if (status == PayoutTransferStatus.FAILED) {
                        return new PayoutTransferResult(PayoutTransferStatus.FAILED, "tr_fail_" + payoutId, "BANK_REJECTED");
                    }
                    return new PayoutTransferResult(status, "tr_" + payoutId, null);
                }
            };
        }
    }

    @Test
    void refundsPayoutsSafetyHoldsUnknownLateSuccessFailureRestorationAndReconciliation() throws Exception {
        UUID customerId = createActiveUser("+919870000001");
        UUID listenerId = createActiveUser("+919870000002");
        UUID financeOpId = createActiveUser("+919870000003");
        UUID reviewerId = createActiveUser("+919870000004");
        rbacService.grantRole(null, financeOpId, "FINANCE_OPERATOR", "M7 finance ops");
        rbacService.grantRole(null, reviewerId, "MODERATOR", "M7 listener approval");
        rbacService.grantRole(null, reviewerId, "ADMIN", "M7 ranking");

        String custJwt = issueJwt(customerId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String financeNoMfaJwt = issueJwt(financeOpId, AuthenticatedPrincipal.SCOPE_STAFF, false);
        String financeMfaJwt = issueJwt(financeOpId, AuthenticatedPrincipal.SCOPE_STAFF, true);

        approveListener(listenerId, reviewerId, "ListenerM7", 20_000L);
        String listenerJwt = issueJwt(listenerId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);

        // Fail-closed gate check before compliance approvals exist
        mvc.perform(post("/api/v1/me/payout-beneficiary-verifications")
                        .header("Authorization", "Bearer " + listenerJwt)
                        .header("Idempotency-Key", "ben-blocked-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"m7-payout\",\"accountTypeHint\":\"UPI\",\"destinationInput\":\"ok@upi\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PAYMENT_CLASSIFICATION_REQUIRED"));

        UUID approvalCollectId = insertApproval(PaymentComplianceGate.SCOPE_PAYMENT_COLLECTION);
        UUID approvalPayoutId = insertApproval(PaymentComplianceGate.SCOPE_PAYOUT_DISBURSEMENT);
        try {
            // ==================== 1. REFUNDS & CONCURRENT BOUNDS ====================
            String orderJson = mvc.perform(post("/api/v1/payment-orders")
                            .header("Authorization", "Bearer " + custJwt)
                            .header("Idempotency-Key", "m7-pay-order-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"provider\":\"m7-gateway\",\"amountPaise\":10000}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID paymentId = UUID.fromString(objectMapper.readTree(orderJson).get("id").asText());
            String providerPaymentRef = objectMapper.readTree(orderJson).get("providerPaymentRef").asText();

            String capBody = "{\"eventId\":\"m7-cap-1\",\"providerPaymentRef\":\"" + providerPaymentRef
                    + "\",\"eventType\":\"CAPTURED\",\"amountPaise\":10000,\"currency\":\"INR\"}";
            mvc.perform(post("/api/v1/webhooks/payments/m7-gateway")
                            .header("X-Payment-Signature", "valid-m7-pay-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(capBody))
                    .andExpect(status().isOk());

            UUID custAcc = ledgerContract.getOrCreateUserAccount(
                    customerId, LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
            assertThat(ledgerContract.getNetBalancePaise(custAcc)).isEqualTo(10_000L);

            // Missing MFA / wrong permission is forbidden
            mvc.perform(post("/api/v1/admin/refund-reviews")
                            .header("Authorization", "Bearer " + financeNoMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"paymentId\":\"" + paymentId + "\",\"amountPaise\":6000,\"reason\":\"Partial call issue\"}"))
                    .andExpect(status().isForbidden());

            String revJson = mvc.perform(post("/api/v1/admin/refund-reviews")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"paymentId\":\"" + paymentId + "\",\"amountPaise\":6000,\"reason\":\"Partial call issue\"}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID reviewId = UUID.fromString(objectMapper.readTree(revJson).get("id").asText());

            mvc.perform(post("/api/v1/admin/refund-reviews/" + reviewId + "/decisions")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"approve\":true,\"reason\":\"Verified ticket\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));

            // Concurrent partial refunds race (6000 + 6000 against 10000): only 1 succeeds
            NEXT_REFUND_OUTCOME.set(PaymentProviderPort.RefundProviderStatus.SUCCEEDED);
            AtomicInteger rfWins = new AtomicInteger();
            AtomicInteger rfConflicts = new AtomicInteger();
            CountDownLatch rfReady = new CountDownLatch(2);
            CountDownLatch rfGo = new CountDownLatch(1);
            String refundUrl = "/api/v1/admin/payments/" + paymentId + "/refunds";
            String refundBody = "{\"amountPaise\":6000,\"reason\":\"Approved partial refund\",\"reviewId\":\"" + reviewId + "\"}";
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<String> rf1 = pool.submit(() -> concurrentRefund(financeMfaJwt, refundUrl, "m7-rf-k1", refundBody, rfReady, rfGo, rfWins, rfConflicts));
                Future<String> rf2 = pool.submit(() -> concurrentRefund(financeMfaJwt, refundUrl, "m7-rf-k2", refundBody, rfReady, rfGo, rfWins, rfConflicts));
                assertThat(rfReady.await(5, TimeUnit.SECONDS)).isTrue();
                rfGo.countDown();
                rf1.get(10, TimeUnit.SECONDS);
                rf2.get(10, TimeUnit.SECONDS);
            }
            assertThat(rfWins.get()).isEqualTo(1);
            assertThat(rfConflicts.get()).isEqualTo(1);
            assertThat(ledgerContract.getNetBalancePaise(custAcc)).isEqualTo(4_000L);

            // Unknown refund outcome -> resolved via signed partial-refund webhook
            NEXT_REFUND_OUTCOME.set(PaymentProviderPort.RefundProviderStatus.UNKNOWN);
            String unkRfJson = mvc.perform(post(refundUrl)
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .header("Idempotency-Key", "m7-rf-unk")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amountPaise\":2000,\"reason\":\"Second partial refund\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.state").value("UNKNOWN"))
                    .andReturn().getResponse().getContentAsString();
            String unkRfRef = objectMapper.readTree(unkRfJson).get("providerRefundRef").asText();
            assertThat(ledgerContract.getNetBalancePaise(custAcc)).isEqualTo(4_000L);

            // Idempotency conflict check
            mvc.perform(post(refundUrl)
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .header("Idempotency-Key", "m7-rf-unk")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amountPaise\":1500,\"reason\":\"Modified payload\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

            String rfWebhook = "{\"eventId\":\"m7-rf-wh-1\",\"providerPaymentRef\":\"" + providerPaymentRef
                    + "\",\"providerRefundRef\":\"" + unkRfRef + "\",\"eventType\":\"REFUND_SUCCEEDED\",\"amountPaise\":2000,\"currency\":\"INR\"}";
            mvc.perform(post("/api/v1/webhooks/payments/m7-gateway")
                            .header("X-Payment-Signature", "valid-m7-pay-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(rfWebhook))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PROCESSED"));
            assertThat(ledgerContract.getNetBalancePaise(custAcc)).isEqualTo(2_000L);

            // Duplicate webhook event ignored
            mvc.perform(post("/api/v1/webhooks/payments/m7-gateway")
                            .header("X-Payment-Signature", "valid-m7-pay-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(rfWebhook))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DUPLICATE_IGNORED"));

            // ==================== 2. PAYOUTS: EARNINGS -> TERMS -> BENEFICIARY -> RACE -> HOLD -> UNKNOWN -> LATE SUCCESS -> FAILURE RESTORE ====================
            // Generate 2000 paise net earning for listener via real session (customer has 2000 unearned paise left!)
            // 15s at 20,000 paise/min = 5000 paise raw, bounded by ceiling 2000 paise; 70% listener share = 1400 paise net.
            // Let's keep customer ceiling = 2000 paise AND also let listener earn 1400 paise net (>= 500 paise threshold).
            presenceService.setAvailability(listenerId, true);
            long listenerNetEarned = generateAvailableEarning(custJwt, listenerJwt, customerId, listenerId, 2_000L);
            assertThat(listenerNetEarned).isEqualTo(1_400L);
            UUID listenerPayableAcc = ledgerContract.getOrCreateUserAccount(
                    listenerId, LedgerContract.CODE_LISTENER_PAYABLE, AccountType.LIABILITY, EntrySide.CREDIT);
            assertThat(ledgerContract.getNetBalancePaise(listenerPayableAcc)).isEqualTo(1_400L);

            // Publish payout terms (min threshold = 400 paise)
            String termsJson = mvc.perform(post("/api/v1/admin/payout-terms/versions")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"version\":\"m7-v1\",\"thresholdPaise\":400,\"frequency\":\"WEEKLY\",\"deductionPolicyRef\":\"tds-1\",\"cutoffPolicyRef\":\"cutoff-1\"}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID termsVersionId = UUID.fromString(objectMapper.readTree(termsJson).get("id").asText());

            // Verify beneficiary
            String benJson = mvc.perform(post("/api/v1/me/payout-beneficiary-verifications")
                            .header("Authorization", "Bearer " + listenerJwt)
                            .header("Idempotency-Key", "ben-m7-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"provider\":\"m7-payout\",\"accountTypeHint\":\"UPI\",\"destinationInput\":\"listener@upi\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.fullyVerified").value(true))
                    .andReturn().getResponse().getContentAsString();
            UUID beneficiaryId = UUID.fromString(objectMapper.readTree(benJson).get("id").asText());

            // Payout request rejected before accepting terms
            mvc.perform(post("/api/v1/me/payout-requests")
                            .header("Authorization", "Bearer " + listenerJwt)
                            .header("Idempotency-Key", "po-before-terms")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"beneficiaryId\":\"" + beneficiaryId + "\",\"amountPaise\":1000}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("PAYOUT_TERMS_ACCEPTANCE_REQUIRED"));

            mvc.perform(post("/api/v1/me/payout-terms/acceptances")
                            .header("Authorization", "Bearer " + listenerJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"versionId\":\"" + termsVersionId + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.acknowledgedByCaller").value(true));

            // Concurrent payout allocation race: two 1000 paise requests against 1400 available -> 1 wins, 1 fails 409
            AtomicInteger poWins = new AtomicInteger();
            AtomicInteger poConflicts = new AtomicInteger();
            CountDownLatch poReady = new CountDownLatch(2);
            CountDownLatch poGo = new CountDownLatch(1);
            String poBody = "{\"beneficiaryId\":\"" + beneficiaryId + "\",\"amountPaise\":1000}";
            UUID po1Id;
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<UUID> p1 = pool.submit(() -> concurrentPayoutReq(listenerJwt, "po-race-1", poBody, poReady, poGo, poWins, poConflicts));
                Future<UUID> p2 = pool.submit(() -> concurrentPayoutReq(listenerJwt, "po-race-2", poBody, poReady, poGo, poWins, poConflicts));
                assertThat(poReady.await(5, TimeUnit.SECONDS)).isTrue();
                poGo.countDown();
                UUID r1 = p1.get(10, TimeUnit.SECONDS);
                UUID r2 = p2.get(10, TimeUnit.SECONDS);
                po1Id = r1 != null ? r1 : r2;
            }
            assertThat(poWins.get()).isEqualTo(1);
            assertThat(poConflicts.get()).isEqualTo(1);
            assertThat(earningsContract.getEarningsSummary(listenerId).availablePaise()).isEqualTo(400L);
            assertThat(earningsContract.getEarningsSummary(listenerId).payoutRequestedPaise()).isEqualTo(1_000L);
            assertThat(ledgerContract.getNetBalancePaise(listenerPayableAcc)).isEqualTo(400L);

            // Safety/payout hold blocks approval, release restores approval ability
            String holdJson = mvc.perform(post("/api/v1/admin/listeners/" + listenerId + "/payout-holds")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ruleVersion\":\"1.0\",\"reason\":\"Routine velocity check\"}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID holdId = UUID.fromString(objectMapper.readTree(holdJson).get("id").asText());

            mvc.perform(post("/api/v1/admin/payout-requests/" + po1Id + "/decisions")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"approve\":true,\"reason\":\"Approve check\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("PAYOUT_HOLD_ACTIVE"));

            mvc.perform(post("/api/v1/admin/payout-holds/" + holdId + "/releases")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"Cleared\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.active").value(false));

            // Provider timeout -> payout stays UNKNOWN (funds still locked!)
            NEXT_PAYOUT_OUTCOME.set(PayoutProviderPort.PayoutTransferStatus.UNKNOWN);
            String dispJson = mvc.perform(post("/api/v1/admin/payout-requests/" + po1Id + "/decisions")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"approve\":true,\"reason\":\"Disburse batch\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("UNKNOWN"))
                    .andReturn().getResponse().getContentAsString();
            String transferRef1 = objectMapper.readTree(dispJson).get("latestTransferRef").asText();
            assertThat(earningsContract.getEarningsSummary(listenerId).availablePaise()).isEqualTo(400L);

            // Late webhook PAYOUT_SUCCEEDED finalizes UNKNOWN -> PAID; subsequent late FAILED is ignored
            String poSuccWh = "{\"eventId\":\"m7-po-succ-1\",\"payoutId\":\"" + po1Id + "\",\"transferRef\":\"" + transferRef1
                    + "\",\"eventType\":\"PAYOUT_SUCCEEDED\",\"amountPaise\":1000,\"currency\":\"INR\"}";
            mvc.perform(post("/api/v1/webhooks/payouts/m7-payout")
                            .header("X-Payout-Signature", "valid-m7-payout-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(poSuccWh))
                    .andExpect(status().isOk());

            String poFailAfterPaidWh = "{\"eventId\":\"m7-po-late-fail\",\"payoutId\":\"" + po1Id + "\",\"transferRef\":\"" + transferRef1
                    + "\",\"eventType\":\"PAYOUT_FAILED\",\"amountPaise\":1000,\"currency\":\"INR\",\"failureReason\":\"LATE\"}";
            mvc.perform(post("/api/v1/webhooks/payouts/m7-payout")
                            .header("X-Payout-Signature", "valid-m7-payout-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(poFailAfterPaidWh))
                    .andExpect(status().isOk());

            mvc.perform(get("/api/v1/me/payout-requests/" + po1Id)
                            .header("Authorization", "Bearer " + listenerJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("PAID"));
            assertThat(earningsContract.getEarningsSummary(listenerId).paidPaise()).isEqualTo(1_000L);
            assertThat(earningsContract.getEarningsSummary(listenerId).availablePaise()).isEqualTo(400L);

            // Definitive FAILED payout restores reserved 400 paise back to AVAILABLE and reverses ledger reserve
            String po2Json = mvc.perform(post("/api/v1/me/payout-requests")
                            .header("Authorization", "Bearer " + listenerJwt)
                            .header("Idempotency-Key", "po-fail-restore")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"beneficiaryId\":\"" + beneficiaryId + "\",\"amountPaise\":400}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID po2Id = UUID.fromString(objectMapper.readTree(po2Json).get("id").asText());

            NEXT_PAYOUT_OUTCOME.set(PayoutProviderPort.PayoutTransferStatus.FAILED);
            mvc.perform(post("/api/v1/admin/payout-requests/" + po2Id + "/decisions")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"approve\":true,\"reason\":\"Retry fail test\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("FAILED"));
            assertThat(earningsContract.getEarningsSummary(listenerId).availablePaise()).isEqualTo(400L);
            assertThat(ledgerContract.getNetBalancePaise(listenerPayableAcc)).isEqualTo(400L);

            // ==================== 3. RECONCILIATION RUN & OPERATOR RESOLUTION ====================
            Instant periodStart = Instant.now().minusSeconds(300);
            Instant periodEnd = Instant.now().plusSeconds(60);
            // Supply 1 exact match (payment at 9500 -> AMOUNT_MISMATCH to verify discrepancy!), 1 unexpected external item
            String recReq = String.format("""
                    {
                      "provider": "m7-gateway",
                      "periodStart": "%s",
                      "periodEnd": "%s",
                      "statementEntries": [
                        {"type": "PAYMENT", "providerRef": "%s", "amountPaise": 9500, "observedStatus": "CAPTURED"},
                        {"type": "PAYMENT", "providerRef": "pg_orphan_ext", "amountPaise": 777, "observedStatus": "CAPTURED"}
                      ]
                    }
                    """, periodStart, periodEnd, providerPaymentRef);

            String runJson = mvc.perform(post("/api/v1/admin/reconciliations")
                            .header("Authorization", "Bearer " + financeMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(recReq))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("DISCREPANCIES_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            UUID runId = UUID.fromString(objectMapper.readTree(runJson).get("id").asText());

            String itemsJson = mvc.perform(get("/api/v1/admin/reconciliations/" + runId + "/items")
                            .header("Authorization", "Bearer " + financeMfaJwt))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode items = objectMapper.readTree(itemsJson);
            assertThat(items).anySatisfy(n -> {
                assertThat(n.get("itemType").asText()).isEqualTo("LEDGER_INVARIANT");
                assertThat(n.get("status").asText()).isEqualTo("MATCHED");
                assertThat(n.get("observedPaise").asLong()).isZero();
            });
            assertThat(items).anySatisfy(n -> {
                assertThat(n.get("providerRef").asText()).isEqualTo("pg_orphan_ext");
                assertThat(n.get("status").asText()).isEqualTo("MISSING_LOCAL");
            });

            // Resolve every open discrepancy item -> run completes cleanly
            for (JsonNode item : items) {
                String st = item.get("status").asText();
                if (!"MATCHED".equals(st) && !"RESOLVED".equals(st)) {
                    UUID itemId = UUID.fromString(item.get("id").asText());
                    mvc.perform(post("/api/v1/admin/reconciliation-items/" + itemId + "/resolutions")
                                    .header("Authorization", "Bearer " + financeMfaJwt)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"action\":\"QUARANTINED_INVESTIGATED\",\"reason\":\"Reviewed M7 discrepancy\"}"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.status").value("RESOLVED"));
                }
            }
            assertThat(ledgerContract.totalLedgerImbalancePaise()).isZero();
        } finally {
            presenceService.setAvailability(listenerId, false);
            deleteApproval(approvalCollectId);
            deleteApproval(approvalPayoutId);
        }
    }

    private long generateAvailableEarning(
            String custJwt, String listenerJwt, UUID customerId, UUID listenerId, long ceilingPaise) throws Exception {
        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();

        String qBody = String.format(
                "{\"listenerId\":\"%s\",\"intentId\":\"%s\",\"languageId\":\"%s\",\"styleId\":\"%s\",\"authorizedCeilingPaise\":%d}",
                listenerId, intentId, langId, styleId, ceilingPaise);
        String qJson = mvc.perform(post("/api/v1/session-quotes")
                        .header("Authorization", "Bearer " + custJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String quoteId = objectMapper.readTree(qJson).get("quoteId").asText();

        String sJson = mvc.perform(post("/api/v1/sessions")
                        .header("Authorization", "Bearer " + custJwt)
                        .header("Idempotency-Key", "m7-sess-" + quoteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":\"" + quoteId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID sessionId = UUID.fromString(objectMapper.readTree(sJson).get("id").asText());

        mvc.perform(post("/api/v1/sessions/" + sessionId + "/acceptance")
                        .header("Authorization", "Bearer " + listenerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedEpoch\":1}"))
                .andExpect(status().isOk());

        String tokJson = mvc.perform(post("/api/v1/sessions/" + sessionId + "/rtc-tokens")
                        .header("Authorization", "Bearer " + custJwt))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String roomId = objectMapper.readTree(tokJson).get("providerRoomId").asText();

        Instant base = Instant.now().minusSeconds(12);
        sendRtc("m7-j1", roomId, customerId, "PARTICIPANT_JOINED", base);
        sendRtc("m7-j2", roomId, listenerId, "PARTICIPANT_JOINED", base);
        sendRtc("m7-l1", roomId, listenerId, "PARTICIPANT_LEFT", base.plusSeconds(10));

        mvc.perform(post("/api/v1/sessions/" + sessionId + "/termination")
                        .header("Authorization", "Bearer " + custJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"USER_ENDED\"}"))
                .andExpect(status().isOk());

        var earnings = settlementService.listListenerEarnings(listenerId, 0, 10);
        UUID earningId = earnings.getFirst().earningId();
        earningsContract.releasePendingToAvailable(earningId, "m7-release");
        return earnings.getFirst().netEarningPaise();
    }

    private void sendRtc(String eventId, String roomId, UUID userId, String type, Instant at) throws Exception {
        String body = String.format(
                "{\"eventId\":\"%s\",\"providerRoomId\":\"%s\",\"roomEpoch\":1,\"userId\":\"%s\",\"connectionEpoch\":1,\"eventType\":\"%s\",\"occurredAt\":\"%s\"}",
                eventId, roomId, userId, type, at);
        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", devRtcAdapter.sign(body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    private String concurrentRefund(
            String jwt, String url, String key, String body,
            CountDownLatch ready, CountDownLatch go, AtomicInteger wins, AtomicInteger conflicts) throws Exception {
        ready.countDown();
        go.await(5, TimeUnit.SECONDS);
        var res = mvc.perform(post(url)
                        .header("Authorization", "Bearer " + jwt)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse();
        if (res.getStatus() == 201) {
            wins.incrementAndGet();
        } else {
            assertThat(res.getStatus()).isEqualTo(409);
            conflicts.incrementAndGet();
        }
        return res.getContentAsString();
    }

    private UUID concurrentPayoutReq(
            String jwt, String key, String body,
            CountDownLatch ready, CountDownLatch go, AtomicInteger wins, AtomicInteger conflicts) throws Exception {
        ready.countDown();
        go.await(5, TimeUnit.SECONDS);
        var res = mvc.perform(post("/api/v1/me/payout-requests")
                        .header("Authorization", "Bearer " + jwt)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse();
        if (res.getStatus() == 201) {
            wins.incrementAndGet();
            return UUID.fromString(objectMapper.readTree(res.getContentAsString()).get("id").asText());
        }
        assertThat(res.getStatus()).isEqualTo(409);
        conflicts.incrementAndGet();
        return null;
    }

    private UUID insertApproval(String scope) throws Exception {
        UUID id = UUID.randomUUID();
        try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
             var ps = conn.prepareStatement("INSERT INTO platform.compliance_approvals (id, scope, version, evidence_ref, effective_at, active) VALUES (?, ?, '1.0', 'm7-test', ?, true)")) {
            ps.setObject(1, id);
            ps.setString(2, scope);
            ps.setTimestamp(3, Timestamp.from(Instant.now().minusSeconds(10)));
            ps.executeUpdate();
        }
        return id;
    }

    private void deleteApproval(UUID id) throws Exception {
        try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
             var ps = conn.prepareStatement("DELETE FROM platform.compliance_approvals WHERE id = ?")) {
            ps.setObject(1, id);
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

    private String issueJwt(UUID userId, String scope, boolean mfaVerified) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(), scope, mfaVerified);
    }
}
