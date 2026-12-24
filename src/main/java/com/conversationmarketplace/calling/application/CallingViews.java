package com.conversationmarketplace.calling.application;

import com.conversationmarketplace.calling.contracts.CallSessionState;

import java.time.Instant;
import java.util.UUID;

public final class CallingViews {
    private CallingViews() {
    }

    public record SessionQuoteView(
            UUID quoteId,
            UUID customerId,
            UUID listenerId,
            UUID intentId,
            UUID languageId,
            UUID dialectId,
            UUID styleId,
            long paisePerUnit,
            int unitMs,
            String currency,
            String billingPolicyVersion,
            String taxPolicyVersion,
            String disclosureVersion,
            long authorizedLimitPaise,
            Instant expiresAt
    ) {
    }

    public record SessionView(
            UUID id,
            UUID quoteId,
            UUID customerId,
            UUID listenerId,
            UUID intentId,
            UUID languageId,
            CallSessionState state,
            String outcome,
            long roomEpoch,
            long paisePerUnit,
            int unitMs,
            String currency,
            long authorizedLimitPaise,
            long billableMs,
            Instant requestedAt,
            Instant ringDeadline,
            Instant connectDeadline,
            Instant reconnectDeadline,
            Instant connectedAt,
            Instant endedAt,
            String terminationReason,
            String settlementStatus
    ) {
    }

    public record FeedbackView(
            UUID id,
            UUID sessionId,
            UUID authorId,
            int rating,
            String comment,
            Instant createdAt
    ) {
    }

    public record HeartbeatAckView(
            UUID sessionId,
            CallSessionState state,
            long billableMs,
            Instant serverTime
    ) {
    }
}
