package com.conversationmarketplace.platform.contracts;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable event metadata. Payload must contain a minimized JSON object, never credentials. */
public record OutboxEvent(UUID id, String aggregateType, UUID aggregateId,
                          String eventType, String payload, Instant occurredAt) {
    public OutboxEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        requireText(aggregateType, 64, "aggregateType");
        requireText(eventType, 128, "eventType");
        requireText(payload, 65536, "payload");
    }

    private static void requireText(String value, int maximum, String field) {
        if (value == null || value.isBlank() || value.length() > maximum) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }
}
