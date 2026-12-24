package com.conversationmarketplace.applications.contracts;

import java.time.Instant;
import java.util.UUID;

public final class ApplicationViews {
    private ApplicationViews() {
    }

    public record ListenerApplicationView(
            UUID id,
            UUID userId,
            ListenerApplicationStatus status,
            int declaredAge,
            String displayName,
            String bio,
            UUID avatarId,
            String availabilitySummary,
            String policyVersion,
            Instant submittedAt,
            UUID reviewerId,
            String decisionReason,
            Instant decidedAt,
            Instant updatedAt
    ) {
    }

    public record ApplicationEventView(
            UUID id,
            UUID applicationId,
            String fromState,
            String toState,
            UUID actorId,
            String reason,
            Instant occurredAt
    ) {
    }
}
