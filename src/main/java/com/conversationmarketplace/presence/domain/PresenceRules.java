package com.conversationmarketplace.presence.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

/** Pure domain rules for presence eligibility, availability slots, and reservation locks. */
public final class PresenceRules {
    private PresenceRules() {
    }

    public static void validateSlotWindow(Instant startsAt, Instant endsAt, String timeZone) {
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("INVALID_AVAILABILITY_SLOT");
        }
        try {
            ZoneId.of(timeZone);
        } catch (Exception ex) {
            throw new IllegalArgumentException("INVALID_TIME_ZONE");
        }
    }

    public static boolean hasFreeReservationSlot(UUID activeSessionId, Instant reservationExpiresAt, Instant at) {
        return activeSessionId == null || reservationExpiresAt == null || !reservationExpiresAt.isAfter(at);
    }
}
