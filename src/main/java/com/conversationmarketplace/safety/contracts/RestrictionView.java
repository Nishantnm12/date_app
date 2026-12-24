package com.conversationmarketplace.safety.contracts;

import java.time.Instant;
import java.util.UUID;

public record RestrictionView(
        UUID id,
        UUID userId,
        RestrictionScope scope,
        String reason,
        UUID actorId,
        Instant startsAt,
        Instant endsAt,
        RestrictionStatus status,
        UUID liftedBy,
        String liftedReason,
        Instant liftedAt
) {
}
