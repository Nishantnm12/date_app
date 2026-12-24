package com.conversationmarketplace.presence.application;

import java.time.Instant;
import java.util.UUID;

public final class PresenceViews {
    private PresenceViews() {
    }

    public record AvailabilityView(
            UUID listenerId,
            boolean availableIntent,
            boolean onlineInRedis,
            boolean busy,
            long statusVersion,
            Instant updatedAt
    ) {
    }

    public record AvailabilitySlotView(
            UUID id,
            UUID listenerId,
            Instant startsAt,
            Instant endsAt,
            String timeZone
    ) {
    }
}
