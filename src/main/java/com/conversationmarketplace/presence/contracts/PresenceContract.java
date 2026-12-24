package com.conversationmarketplace.presence.contracts;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** Cross-module contract for listener online presence, availability eligibility, and match reservations. */
public interface PresenceContract {
    boolean isOnlineAndEligible(UUID listenerId, Instant at);

    Set<UUID> filterOnlineAndEligible(Collection<UUID> candidateListenerIds, Instant at);

    boolean tryReserveForMatch(UUID listenerId, UUID matchSessionId, Duration holdDuration, Instant at);

    void releaseMatchReservation(UUID listenerId, UUID matchSessionId);
}
