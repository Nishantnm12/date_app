package com.conversationmarketplace.discovery.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Pure domain rules separating hard eligibility filters from configurable 7-factor ranking. */
public final class DiscoveryRankingRules {
    private DiscoveryRankingRules() {
    }

    public record RankingWeights(
            double intentWeight,
            double languageWeight,
            double styleWeight,
            double availabilityWeight,
            double reliabilityWeight,
            double qualityWeight,
            double repeatWeight
    ) {
        public RankingWeights {
            if (intentWeight < 0 || languageWeight < 0 || styleWeight < 0
                    || availabilityWeight < 0 || reliabilityWeight < 0
                    || qualityWeight < 0 || repeatWeight < 0) {
                throw new IllegalArgumentException("NEGATIVE_RANKING_WEIGHT");
            }
            double sum = intentWeight + languageWeight + styleWeight + availabilityWeight
                    + reliabilityWeight + qualityWeight + repeatWeight;
            if (sum <= 0.0) {
                throw new IllegalArgumentException("ZERO_RANKING_WEIGHT_SUM");
            }
        }

        public double total() {
            return intentWeight + languageWeight + styleWeight + availabilityWeight
                    + reliabilityWeight + qualityWeight + repeatWeight;
        }
    }

    public static boolean passesHardEligibility(
            UUID customerId,
            UUID listenerId,
            boolean listenerProfileActive,
            boolean listenerOnlineAndAvailable,
            boolean blockedEitherDirection,
            boolean listenerRestricted,
            UUID requiredIntentId,
            Set<UUID> requiredLanguageIds,
            Set<UUID> listenerIntentIds,
            Set<UUID> listenerLanguageIds) {
        if (customerId.equals(listenerId)) {
            return false;
        }
        if (!listenerProfileActive || !listenerOnlineAndAvailable) {
            return false;
        }
        if (blockedEitherDirection || listenerRestricted) {
            return false;
        }
        if (requiredIntentId != null && !listenerIntentIds.contains(requiredIntentId)) {
            return false;
        }
        if (requiredLanguageIds != null && !requiredLanguageIds.isEmpty()) {
            return listenerLanguageIds.stream().anyMatch(requiredLanguageIds::contains);
        }
        return true;
    }

    public static double scoreCandidate(
            RankingWeights weights,
            UUID requiredIntentId,
            UUID preferredStyleId,
            Set<UUID> requiredLanguageIds,
            Map<UUID, Set<UUID>> requiredDialectsByLang,
            Set<UUID> listenerIntentIds,
            Set<UUID> listenerStyleIds,
            Set<UUID> listenerLanguageIds,
            Map<UUID, Set<UUID>> listenerDialectsByLang,
            boolean online,
            BigDecimal reliabilityProjection,
            BigDecimal qualityProjection,
            boolean isRepeatListener) {
        double intentFit = (requiredIntentId != null && listenerIntentIds.contains(requiredIntentId)) ? 1.0 : 0.0;

        double langFit = 0.0;
        if (requiredLanguageIds != null && !requiredLanguageIds.isEmpty()) {
            boolean langMatched = listenerLanguageIds.stream().anyMatch(requiredLanguageIds::contains);
            if (langMatched) {
                boolean dialectRequested = requiredDialectsByLang != null
                        && requiredDialectsByLang.values().stream().anyMatch(s -> !s.isEmpty());
                if (!dialectRequested) {
                    langFit = 1.0;
                } else {
                    boolean dialectMatched = requiredDialectsByLang.entrySet().stream()
                            .anyMatch(e -> {
                                Set<UUID> listenerDialects = listenerDialectsByLang.getOrDefault(e.getKey(), Set.of());
                                return e.getValue().stream().anyMatch(listenerDialects::contains);
                            });
                    langFit = dialectMatched ? 1.0 : 0.7;
                }
            }
        }

        double styleFit = (preferredStyleId != null && listenerStyleIds.contains(preferredStyleId)) ? 1.0 : 0.0;
        double availabilityFit = online ? 1.0 : 0.0;
        double reliabilityFit = clamp01(reliabilityProjection == null ? 0.0 : reliabilityProjection.doubleValue());
        double qualityFit = clamp01(qualityProjection == null ? 0.0 : qualityProjection.doubleValue() / 5.0);
        double repeatFit = isRepeatListener ? 1.0 : 0.0;

        double weightedSum = intentFit * weights.intentWeight()
                + langFit * weights.languageWeight()
                + styleFit * weights.styleWeight()
                + availabilityFit * weights.availabilityWeight()
                + reliabilityFit * weights.reliabilityWeight()
                + qualityFit * weights.qualityWeight()
                + repeatFit * weights.repeatWeight();
        return Math.round((weightedSum / weights.total()) * 10000.0) / 10000.0;
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
