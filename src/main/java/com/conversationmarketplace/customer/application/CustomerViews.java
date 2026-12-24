package com.conversationmarketplace.customer.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CustomerViews {
    private CustomerViews() {
    }

    public record CustomerProfileView(
            UUID userId,
            String displayName,
            UUID avatarId,
            String avatarAssetKey,
            Long dailySpendLimitPaise,
            Long weeklySpendLimitPaise,
            Instant updatedAt
    ) {
    }

    public record DialectSelection(UUID languageId, UUID dialectId) {
    }

    public record CustomerPreferencesView(
            UUID userId,
            UUID intentId,
            UUID preferredStyleId,
            List<UUID> languageIds,
            List<DialectSelection> dialects,
            List<UUID> tagIds,
            Instant updatedAt
    ) {
    }

    public record RepeatListenerView(UUID listenerId, Instant createdAt) {
    }
}
