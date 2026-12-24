package com.conversationmarketplace.safety.contracts;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** Cross-module contract for effective safety restriction checks and enforcement. */
public interface SafetyContract {
    boolean isRestrictedFromCalling(UUID userId, Instant at);

    Set<UUID> findRestrictedUserIds(Collection<UUID> userIds, Instant at);

    RestrictionView applyRestriction(
            UUID actorId,
            UUID targetUserId,
            RestrictionScope scope,
            Instant endsAtOrNull,
            String reason);

    RestrictionView liftRestriction(UUID actorId, UUID restrictionId, String reason);
}
