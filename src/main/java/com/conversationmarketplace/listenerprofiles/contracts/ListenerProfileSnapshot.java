package com.conversationmarketplace.listenerprofiles.contracts;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Safe public listener profile snapshot containing all FR-LIS-006 fields and zero private PII. */
public record ListenerProfileSnapshot(
        UUID listenerId,
        String displayName,
        String bio,
        UUID avatarId,
        String avatarAssetKey,
        ListenerProfileStatus status,
        Set<UUID> languageIds,
        Map<UUID, Set<UUID>> dialectIdsByLanguage,
        Set<UUID> intentIds,
        Set<UUID> styleIds,
        Set<UUID> tagIds,
        String approvedVoiceObjectKey,
        long currentRatePaisePerUnit,
        int currentRateUnitMs,
        String currency,
        String ratePolicyVersion,
        boolean kycVerified,
        boolean trainingPassed,
        BigDecimal qualityProjection,
        BigDecimal reliabilityProjection
) {
}
