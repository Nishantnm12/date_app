package com.conversationmarketplace.discovery.contracts;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Safe discoverable listener card; excludes phone, email, KYC references, and private data. */
public record PublicListenerCard(
        UUID listenerId,
        String displayName,
        String bio,
        UUID avatarId,
        String avatarAssetKey,
        Set<UUID> languageIds,
        Map<UUID, Set<UUID>> dialectIdsByLanguage,
        Set<UUID> intentIds,
        Set<UUID> styleIds,
        Set<UUID> tagIds,
        String approvedVoiceObjectKey,
        long ratePaisePerUnit,
        int rateUnitMs,
        String currency,
        String ratePolicyVersion,
        boolean kycVerified,
        boolean trainingPassed,
        boolean online,
        BigDecimal qualityScore,
        BigDecimal reliabilityScore,
        double matchScore
) {
}
