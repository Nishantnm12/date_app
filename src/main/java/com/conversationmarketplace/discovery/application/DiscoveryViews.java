package com.conversationmarketplace.discovery.application;

import com.conversationmarketplace.discovery.contracts.PublicListenerCard;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class DiscoveryViews {
    private DiscoveryViews() {
    }

    public record InstantMatchView(
            UUID matchAttemptId,
            String status,
            UUID reservedSessionId,
            PublicListenerCard matchedListener,
            Long ratePaisePerUnit,
            Integer rateUnitMs,
            String currency,
            String ratePolicyVersion,
            String rankingVersion,
            Instant createdAt
    ) {
    }

    public record RankingConfigView(
            UUID id,
            String version,
            BigDecimal intentWeight,
            BigDecimal languageWeight,
            BigDecimal styleWeight,
            BigDecimal availabilityWeight,
            BigDecimal reliabilityWeight,
            BigDecimal qualityWeight,
            BigDecimal repeatWeight,
            boolean active,
            Instant effectiveAt
    ) {
    }
}
