package com.conversationmarketplace.ledger.application;

import com.conversationmarketplace.ledger.contracts.EntrySide;

import java.time.Instant;
import java.util.UUID;

public final class LedgerViews {
    private LedgerViews() {
    }

    public record UsageBalanceView(
            UUID userId,
            String currency,
            long availablePaise
    ) {
    }

    public record FinancialTransactionView(
            UUID entryId,
            UUID journalId,
            UUID accountId,
            EntrySide side,
            long amountPaise,
            String currency,
            Instant occurredAt
    ) {
    }
}
