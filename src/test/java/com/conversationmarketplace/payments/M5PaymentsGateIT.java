package com.conversationmarketplace.payments;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.FundingPort;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.payments.contracts.PaymentProviderPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(M5PaymentsGateIT.TestProviderConfig.class)
class M5PaymentsGateIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired PaymentComplianceGate complianceGate;
    @Autowired FundingPort fundingPort;
    @Autowired LedgerContract ledgerContract;
    @Autowired JdbcTemplate jdbcTemplate;

    @TestConfiguration
    static class TestProviderConfig {
        @Bean
        PaymentProviderPort testPaymentGateway() {
            return new PaymentProviderPort() {
                @Override public String providerName() { return "test-gateway"; }
                @Override public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
                    return "valid-test-sig".equals(signatureHeader);
                }
                @Override public ProviderOrderResult createOrder(UUID userId, UUID paymentId, long amountPaise, String currency, String idempotencyKey) {
                    return new ProviderOrderResult("pg_ref_" + paymentId);
                }
            };
        }
    }

    @Test
    void complianceGateFailsClosedByDefaultAndApprovedTestScopeEnforcesSignaturesIdempotencyAndBudgetFences() throws Exception {
        UUID userA = createActiveUser("+919801000001");
        UUID userB = createActiveUser("+919801000002");
        String jwtA = issueJwt(userA);
        String jwtB = issueJwt(userB);

        // 1. Default state: FR-PAY-002 compliance gate fails closed (503) for orders, funding, and webhooks
        assertThat(complianceGate.isScopeApproved(PaymentComplianceGate.SCOPE_PAYMENT_COLLECTION, Instant.now())).isFalse();

        mvc.perform(post("/api/v1/payment-orders")
                        .header("Authorization", "Bearer " + jwtA)
                        .header("Idempotency-Key", "order-unapproved-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"test-gateway\",\"amountPaise\":50000}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PAYMENT_CLASSIFICATION_REQUIRED"));

        assertThatThrownBy(() -> fundingPort.reserveForSession(
                userA, UUID.randomUUID(), 5000L, "1.0", Instant.now().plusSeconds(300)))
                .isInstanceOf(ApiProblemException.class);

        // Invalid signature always returns 401 and writes zero inbox events
        Integer inboxBefore = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM platform.inbox_events WHERE provider = 'test-gateway'", Integer.class);
        mvc.perform(post("/api/v1/webhooks/payments/test-gateway")
                        .header("X-Payment-Signature", "forged")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"evt-1\",\"providerPaymentRef\":\"x\",\"eventType\":\"CAPTURED\",\"amountPaise\":50000,\"currency\":\"INR\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

        Integer inboxAfter = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM platform.inbox_events WHERE provider = 'test-gateway'", Integer.class);
        assertThat(inboxAfter).isEqualTo(inboxBefore);

        // 2. Test-only compliance approval row inserted via migrator role (cleaned up in finally)
        UUID approvalId = UUID.randomUUID();
        try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
             var ps = conn.prepareStatement("INSERT INTO platform.compliance_approvals (id, scope, version, evidence_ref, effective_at, active) VALUES (?, ?, '1.0', 'test-only-classification', ?, true)")) {
            ps.setObject(1, approvalId);
            ps.setString(2, PaymentComplianceGate.SCOPE_PAYMENT_COLLECTION);
            ps.setTimestamp(3, Timestamp.from(Instant.now().minusSeconds(10)));
            ps.executeUpdate();
        }
        try {

            // Idempotent order creation & conflict check
            String orderJson = mvc.perform(post("/api/v1/payment-orders")
                            .header("Authorization", "Bearer " + jwtA)
                            .header("Idempotency-Key", "order-key-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"provider\":\"test-gateway\",\"amountPaise\":50000}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.state").value("INITIATED"))
                    .andReturn().getResponse().getContentAsString();
            var orderNode = objectMapper.readTree(orderJson);
            String paymentId = orderNode.get("id").asText();
            String providerRef = orderNode.get("providerPaymentRef").asText();

            mvc.perform(post("/api/v1/payment-orders")
                            .header("Authorization", "Bearer " + jwtA)
                            .header("Idempotency-Key", "order-key-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"provider\":\"test-gateway\",\"amountPaise\":99999}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

            // IDOR: User B cannot read User A's payment
            mvc.perform(get("/api/v1/me/payments/" + paymentId)
                            .header("Authorization", "Bearer " + jwtB))
                    .andExpect(status().isNotFound());

            // Signed webhook CAPTURED posts balanced ledger journal once; duplicate event ID is ignored safely
            String webhookBody = "{\"eventId\":\"evt-cap-1\",\"providerPaymentRef\":\"" + providerRef + "\",\"eventType\":\"CAPTURED\",\"amountPaise\":50000,\"currency\":\"INR\"}";
            mvc.perform(post("/api/v1/webhooks/payments/test-gateway")
                            .header("X-Payment-Signature", "valid-test-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(webhookBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PROCESSED"));

            mvc.perform(post("/api/v1/webhooks/payments/test-gateway")
                            .header("X-Payment-Signature", "valid-test-sig")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(webhookBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DUPLICATE_IGNORED"));

            UUID customerAcc = ledgerContract.getOrCreateUserAccount(
                    userA, LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
            assertThat(ledgerContract.getNetBalancePaise(customerAcc)).isEqualTo(50_000L);

            // Funding reservation budget fence caps consumed amount at ceiling (no negative balance)
            UUID sessionId = UUID.randomUUID();
            var reservation = fundingPort.reserveForSession(userA, sessionId, 3000L, "1.0", Instant.now().plusSeconds(300));
            assertThat(reservation.ceilingPaise()).isEqualTo(3000L);
            var consumed = fundingPort.consumeAndRelease(sessionId, 4500L);
            assertThat(consumed.consumedPaise()).isEqualTo(3000L);
            assertThat(consumed.releasedPaise()).isZero();
        } finally {
            try (var conn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "marketplace_migrator", "test_migration_only");
                 var ps = conn.prepareStatement("DELETE FROM platform.compliance_approvals WHERE id = ?")) {
                ps.setObject(1, approvalId);
                ps.executeUpdate();
            }
        }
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
