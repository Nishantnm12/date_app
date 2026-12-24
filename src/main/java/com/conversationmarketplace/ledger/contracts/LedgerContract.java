package com.conversationmarketplace.ledger.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Cross-module contract for balanced double-entry ledger postings, reversals, and account balance reads. */
public interface LedgerContract {
    String CURRENCY_INR = "INR";
    String CODE_CUSTOMER_UNEARNED = "CUSTOMER_UNEARNED_FUNDS";
    String CODE_LISTENER_PAYABLE = "LISTENER_PAYABLE";
    String CODE_PROVIDER_CLEARING = "PROVIDER_CLEARING";
    String CODE_PLATFORM_REVENUE = "PLATFORM_REVENUE";
    String CODE_TAX_PAYABLE = "TAX_PAYABLE";
    String CODE_PAYOUT_IN_TRANSIT = "PAYOUT_IN_TRANSIT";

    record PostingLine(UUID accountId, EntrySide side, long amountPaise) {
    }

    record PostingRequest(
            String businessType,
            UUID businessId,
            String idempotencyKey,
            String currency,
            String reason,
            List<PostingLine> lines
    ) {
    }

    record PostedJournalView(
            UUID journalId,
            String businessType,
            UUID businessId,
            UUID reversalOf,
            String currency,
            Instant postedAt,
            List<PostingLine> lines
    ) {
    }

    record AccountBalanceView(
            UUID accountId,
            String code,
            String currency,
            long debitTotalPaise,
            long creditTotalPaise,
            long netBalancePaise
    ) {
    }

    record SessionSettlementView(
            UUID settlementId,
            UUID sessionId,
            UUID journalId,
            long billableMs,
            long chargePaise,
            String calculationVersion,
            String evidenceDigest
    ) {
    }

    UUID getOrCreateUserAccount(UUID userId, String code, AccountType accountType, EntrySide normalSide);

    UUID getSystemAccount(String code);

    PostedJournalView postBalancedJournal(PostingRequest request);

    PostedJournalView reverseJournal(UUID originalJournalId, String idempotencyKey, String reason);

    SessionSettlementView recordSessionSettlement(
            UUID sessionId,
            UUID journalIdOrNull,
            long billableMs,
            long chargePaise,
            String calculationVersion,
            String evidenceDigest);

    java.util.Optional<SessionSettlementView> findSessionSettlement(UUID sessionId);

    AccountBalanceView getAccountBalance(UUID accountId);

    AccountBalanceView rebuildAccountBalance(UUID accountId);

    long getNetBalancePaise(UUID accountId);

    long totalLedgerImbalancePaise();
}
