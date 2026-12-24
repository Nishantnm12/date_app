package com.conversationmarketplace.reconciliation.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReconciliationRulesTest {

    @Test
    void classifiesMatchesMismatchesMissingAndUnexpectedExternalTransactions() {
        UUID pMatched = UUID.randomUUID();
        UUID pMismatch = UUID.randomUUID();
        UUID pMissingExternal = UUID.randomUUID();

        var internals = List.of(
                new ReconciliationRules.InternalRecord(ReconciliationRules.ItemType.PAYMENT, pMatched, "pg_1", 1000L, "CAPTURED"),
                new ReconciliationRules.InternalRecord(ReconciliationRules.ItemType.PAYMENT, pMismatch, "pg_2", 2000L, "CAPTURED"),
                new ReconciliationRules.InternalRecord(ReconciliationRules.ItemType.PAYOUT, pMissingExternal, "tr_3", 500L, "PAID")
        );
        var externals = List.of(
                new ReconciliationRules.StatementEntry(ReconciliationRules.ItemType.PAYMENT, "pg_1", 1000L, "CAPTURED"),
                new ReconciliationRules.StatementEntry(ReconciliationRules.ItemType.PAYMENT, "pg_2", 1800L, "CAPTURED"),
                new ReconciliationRules.StatementEntry(ReconciliationRules.ItemType.PAYMENT, "pg_unexpected", 900L, "CAPTURED")
        );

        var results = ReconciliationRules.reconcile(internals, externals, 0L);

        assertThat(results).anyMatch(r -> r.type() == ReconciliationRules.ItemType.LEDGER_INVARIANT
                && r.status() == ReconciliationRules.ItemStatus.MATCHED);
        assertThat(results).anyMatch(r -> "pg_1".equals(r.providerRef())
                && r.status() == ReconciliationRules.ItemStatus.MATCHED);
        assertThat(results).anyMatch(r -> "pg_2".equals(r.providerRef())
                && r.status() == ReconciliationRules.ItemStatus.AMOUNT_MISMATCH);
        assertThat(results).anyMatch(r -> "tr_3".equals(r.providerRef())
                && r.status() == ReconciliationRules.ItemStatus.MISSING_PROVIDER);
        assertThat(results).anyMatch(r -> "pg_unexpected".equals(r.providerRef())
                && r.status() == ReconciliationRules.ItemStatus.MISSING_LOCAL);
    }
}
