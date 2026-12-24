package com.conversationmarketplace.reconciliation.domain;

import java.util.*;

/** Pure reconciliation matching engine comparing internal records against provider settlement statements. */
public final class ReconciliationRules {
    public enum ItemType {
        PAYMENT,
        REFUND,
        PAYOUT,
        LEDGER_INVARIANT
    }

    public enum ItemStatus {
        MATCHED,
        MISSING_LOCAL,
        MISSING_PROVIDER,
        AMOUNT_MISMATCH,
        STATUS_MISMATCH,
        RESOLVED
    }

    public record InternalRecord(ItemType type, UUID internalId, String providerRef, long amountPaise, String expectedStatus) {
    }

    public record StatementEntry(ItemType type, String providerRef, long amountPaise, String observedStatus) {
    }

    public record MatchedResult(
            ItemType type,
            String providerRef,
            UUID internalRefId,
            long expectedPaise,
            long observedPaise,
            ItemStatus status) {
    }

    private ReconciliationRules() {
    }

    public static List<MatchedResult> reconcile(
            List<InternalRecord> internals,
            List<StatementEntry> statementEntries,
            long ledgerImbalancePaise) {
        List<MatchedResult> results = new ArrayList<>();

        results.add(new MatchedResult(
                ItemType.LEDGER_INVARIANT,
                "LEDGER_GLOBAL_ZERO_IMBALANCE",
                null,
                0L,
                ledgerImbalancePaise,
                ledgerImbalancePaise == 0L ? ItemStatus.MATCHED : ItemStatus.AMOUNT_MISMATCH));

        Map<String, StatementEntry> byKey = new LinkedHashMap<>();
        for (StatementEntry entry : statementEntries) {
            if (entry.providerRef() != null && !entry.providerRef().isBlank()) {
                byKey.put(entry.type().name() + "|" + entry.providerRef().trim(), entry);
            }
        }

        Set<String> matchedKeys = new HashSet<>();
        for (InternalRecord internal : internals) {
            if (internal.providerRef() == null || internal.providerRef().isBlank()) {
                results.add(new MatchedResult(
                        internal.type(), null, internal.internalId(),
                        internal.amountPaise(), 0L, ItemStatus.MISSING_PROVIDER));
                continue;
            }
            String key = internal.type().name() + "|" + internal.providerRef().trim();
            StatementEntry external = byKey.get(key);
            if (external == null) {
                results.add(new MatchedResult(
                        internal.type(), internal.providerRef(), internal.internalId(),
                        internal.amountPaise(), 0L, ItemStatus.MISSING_PROVIDER));
                continue;
            }
            matchedKeys.add(key);
            if (internal.amountPaise() != external.amountPaise()) {
                results.add(new MatchedResult(
                        internal.type(), internal.providerRef(), internal.internalId(),
                        internal.amountPaise(), external.amountPaise(), ItemStatus.AMOUNT_MISMATCH));
            } else if (!internal.expectedStatus().equalsIgnoreCase(external.observedStatus())) {
                results.add(new MatchedResult(
                        internal.type(), internal.providerRef(), internal.internalId(),
                        internal.amountPaise(), external.amountPaise(), ItemStatus.STATUS_MISMATCH));
            } else {
                results.add(new MatchedResult(
                        internal.type(), internal.providerRef(), internal.internalId(),
                        internal.amountPaise(), external.amountPaise(), ItemStatus.MATCHED));
            }
        }

        for (Map.Entry<String, StatementEntry> entry : byKey.entrySet()) {
            if (!matchedKeys.contains(entry.getKey())) {
                StatementEntry unexpected = entry.getValue();
                results.add(new MatchedResult(
                        unexpected.type(), unexpected.providerRef(), null,
                        0L, unexpected.amountPaise(), ItemStatus.MISSING_LOCAL));
            }
        }
        return results;
    }
}
