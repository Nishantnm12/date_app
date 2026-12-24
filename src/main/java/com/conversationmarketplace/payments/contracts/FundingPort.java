package com.conversationmarketplace.payments.contracts;

import java.time.Instant;
import java.util.UUID;

/** Model-neutral session funding reservation and budget-fence port used by calling. */
public interface FundingPort {
    record FundingReservationView(
            UUID id,
            UUID sessionId,
            UUID userId,
            long ceilingPaise,
            long consumedPaise,
            long releasedPaise,
            String state,
            Instant expiresAt
    ) {
    }

    FundingReservationView reserveForSession(
            UUID userId,
            UUID sessionId,
            long ceilingPaise,
            String policyVersion,
            Instant expiresAt);

    FundingReservationView consumeAndRelease(UUID sessionId, long chargePaise);

    void releaseReservation(UUID sessionId);

    long maxAllowedChargePaise(UUID sessionId);
}
