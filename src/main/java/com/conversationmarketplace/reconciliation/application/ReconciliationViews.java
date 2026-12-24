package com.conversationmarketplace.reconciliation.application;

import com.conversationmarketplace.reconciliation.domain.ReconciliationRules;

import java.time.Instant;
import java.util.UUID;

public final class ReconciliationViews {
    private ReconciliationViews() {
    }

    public record ReconciliationRunView(
            UUID id,
            String provider,
            Instant periodStart,
            Instant periodEnd,
            String status,
            int totalItems,
            int discrepancyCount,
            UUID initiatedBy,
            Instant createdAt,
            Instant completedAt
    ) {
    }

    public record ReconciliationItemView(
            UUID id,
            UUID runId,
            ReconciliationRules.ItemType itemType,
            String providerRef,
            UUID internalRefId,
            long expectedPaise,
            long observedPaise,
            ReconciliationRules.ItemStatus status,
            String resolutionAction,
            String resolutionReason,
            UUID resolvedBy,
            Instant resolvedAt,
            Instant createdAt
    ) {
    }
}
