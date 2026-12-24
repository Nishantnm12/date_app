package com.conversationmarketplace.customer.contracts;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Immutable snapshot of a customer's matching preferences and spending limits. */
public record CustomerPreferenceSnapshot(
        UUID customerId,
        UUID intentId,
        UUID preferredStyleId,
        Set<UUID> languageIds,
        Map<UUID, Set<UUID>> dialectIdsByLanguage,
        Set<UUID> tagIds,
        Long dailySpendLimitPaise,
        Long weeklySpendLimitPaise
) {
}
