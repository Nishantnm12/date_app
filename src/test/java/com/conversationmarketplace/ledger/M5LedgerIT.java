package com.conversationmarketplace.ledger;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.ledger.contracts.LedgerContract.PostingLine;
import com.conversationmarketplace.ledger.contracts.LedgerContract.PostingRequest;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M5LedgerIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired LedgerContract ledgerContract;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void balancedPostingReversalRebuildIdempotencyAndDirectSqlRestrictions() throws Exception {
        UUID customerId = createActiveUser("+919800000001");
        UUID listenerId = createActiveUser("+919800000002");
        String customerJwt = issueJwt(customerId);

        UUID customerAcc = ledgerContract.getOrCreateUserAccount(
                customerId, LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
        UUID listenerAcc = ledgerContract.getOrCreateUserAccount(
                listenerId, LedgerContract.CODE_LISTENER_PAYABLE, AccountType.LIABILITY, EntrySide.CREDIT);
        UUID clearingAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);
        UUID revenueAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PLATFORM_REVENUE);

        // Post balanced credit journal (idempotent + conflict check)
        UUID orderId = UUID.randomUUID();
        var j1 = ledgerContract.postBalancedJournal(new PostingRequest(
                "PREFUND", orderId, "prefund:" + orderId, LedgerContract.CURRENCY_INR,
                "Test credit allocation", List.of(
                new PostingLine(clearingAcc, EntrySide.DEBIT, 1000L),
                new PostingLine(customerAcc, EntrySide.CREDIT, 1000L))));
        var replay = ledgerContract.postBalancedJournal(new PostingRequest(
                "PREFUND", orderId, "prefund:" + orderId, LedgerContract.CURRENCY_INR,
                "Test credit allocation", List.of(
                new PostingLine(clearingAcc, EntrySide.DEBIT, 1000L),
                new PostingLine(customerAcc, EntrySide.CREDIT, 1000L))));
        assertThat(replay.journalId()).isEqualTo(j1.journalId());

        assertThatThrownBy(() -> ledgerContract.postBalancedJournal(new PostingRequest(
                "PREFUND", orderId, "prefund:" + orderId, LedgerContract.CURRENCY_INR,
                "Tampered amount", List.of(
                new PostingLine(clearingAcc, EntrySide.DEBIT, 2000L),
                new PostingLine(customerAcc, EntrySide.CREDIT, 2000L)))))
                .isInstanceOf(ApiProblemException.class);

        // Post balanced charge split: 600 -> 420 listener + 180 revenue
        UUID sessionId = UUID.randomUUID();
        var charge = ledgerContract.postBalancedJournal(new PostingRequest(
                "CALL_SETTLEMENT", sessionId, "session:" + sessionId + ":settlement",
                LedgerContract.CURRENCY_INR, "Call settlement", List.of(
                new PostingLine(customerAcc, EntrySide.DEBIT, 600L),
                new PostingLine(listenerAcc, EntrySide.CREDIT, 420L),
                new PostingLine(revenueAcc, EntrySide.CREDIT, 180L))));

        assertThat(ledgerContract.getNetBalancePaise(customerAcc)).isEqualTo(400L);
        assertThat(ledgerContract.getNetBalancePaise(listenerAcc)).isEqualTo(420L);

        // Customer API reflects read-only ledger projections
        mvc.perform(get("/api/v1/me/usage-balance")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availablePaise").value(400));

        mvc.perform(get("/api/v1/me/financial-transactions")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Corrupting cached account_balances and calling rebuildAccountBalance restores exact entry sum
        jdbcTemplate.update("UPDATE platform.account_balances SET credit_total_paise = 999999 WHERE account_id = ?", customerAcc);
        var rebuilt = ledgerContract.rebuildAccountBalance(customerAcc);
        assertThat(rebuilt.netBalancePaise()).isEqualTo(400L);

        // Full reversal restores original balances; duplicate reversal is rejected
        ledgerContract.reverseJournal(charge.journalId(), "rev:" + charge.journalId(), "Dispute approved");
        assertThat(ledgerContract.getNetBalancePaise(customerAcc)).isEqualTo(1000L);
        assertThat(ledgerContract.getNetBalancePaise(listenerAcc)).isZero();

        assertThatThrownBy(() -> ledgerContract.reverseJournal(
                charge.journalId(), "rev-dup:" + charge.journalId(), "Duplicate reversal"))
                .isInstanceOf(ApiProblemException.class);

        // Direct SQL misuse tests under runtime app role (marketplace_app):
        try (Connection conn = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), "marketplace_app", "test_application_only")) {
            conn.setAutoCommit(false);

            // 1. UPDATE/DELETE on journals and ledger_entries are forbidden by DB permissions
            assertThatThrownBy(() -> {
                try (var st = conn.createStatement()) {
                    st.executeUpdate("UPDATE platform.ledger_entries SET amount_paise = 1 WHERE journal_id = '" + j1.journalId() + "'");
                }
            }).isInstanceOf(SQLException.class);
            conn.rollback();

            assertThatThrownBy(() -> {
                try (var st = conn.createStatement()) {
                    st.executeUpdate("DELETE FROM platform.journals WHERE id = '" + j1.journalId() + "'");
                }
            }).isInstanceOf(SQLException.class);
            conn.rollback();

            // 2. Appending an entry to an already-committed journal is rejected by trigger
            assertThatThrownBy(() -> {
                try (var st = conn.createStatement()) {
                    st.executeUpdate("INSERT INTO platform.ledger_entries (id, journal_id, line_no, account_id, side, amount_paise, currency) "
                            + "VALUES (gen_random_uuid(), '" + j1.journalId() + "', 99, '" + customerAcc + "', 'CREDIT', 100, 'INR')");
                }
            }).isInstanceOf(SQLException.class);
            conn.rollback();

            // 3. Unbalanced journal insert is rejected by deferred constraint trigger on commit
            UUID badJournalId = UUID.randomUUID();
            try (var st = conn.createStatement()) {
                st.executeUpdate("INSERT INTO platform.journals (id, business_type, business_id, idempotency_key, posted_at, currency, reason, request_digest) "
                        + "VALUES ('" + badJournalId + "', 'TAMPER', gen_random_uuid(), 'tamper:" + badJournalId + "', now(), 'INR', 'tamper', 'd')");
                st.executeUpdate("INSERT INTO platform.ledger_entries (id, journal_id, line_no, account_id, side, amount_paise, currency) "
                        + "VALUES (gen_random_uuid(), '" + badJournalId + "', 1, '" + clearingAcc + "', 'DEBIT', 500, 'INR')");
                st.executeUpdate("INSERT INTO platform.ledger_entries (id, journal_id, line_no, account_id, side, amount_paise, currency) "
                        + "VALUES (gen_random_uuid(), '" + badJournalId + "', 2, '" + customerAcc + "', 'CREDIT', 400, 'INR')");
            }
            assertThatThrownBy(conn::commit).isInstanceOf(SQLException.class);
            conn.rollback();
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
