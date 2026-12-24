package com.conversationmarketplace.calling.contracts;

import java.time.Instant;
import java.util.UUID;

/** Published when a session reaches a terminal state eligible for settlement recording. */
public record SessionEndedEvent(
        UUID sessionId,
        CallSessionState finalState,
        Instant endedAt
) {
}
