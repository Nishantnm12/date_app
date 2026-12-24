package com.conversationmarketplace.rtc.contracts;

import java.time.Instant;
import java.util.UUID;

/** Normalized trusted RTC media event emitted to calling after provider verification and room/epoch checks. */
public record RtcNormalizedConnectionEvent(
        UUID eventId,
        UUID sessionId,
        long roomEpoch,
        UUID userId,
        long connectionEpoch,
        RtcConnectionEventType eventType,
        Instant occurredAt
) {
}
