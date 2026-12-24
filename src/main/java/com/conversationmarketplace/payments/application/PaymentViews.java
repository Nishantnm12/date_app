package com.conversationmarketplace.payments.application;

import java.time.Instant;
import java.util.UUID;

public final class PaymentViews {
    private PaymentViews() {
    }

    public record PaymentOrderView(
            UUID id,
            UUID userId,
            String provider,
            String providerPaymentRef,
            long amountPaise,
            String currency,
            String state,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record WebhookAckView(
            String provider,
            String providerEventId,
            String status
    ) {
    }

    public record RefundReviewView(
            UUID id,
            UUID paymentId,
            UUID requestedBy,
            long amountPaise,
            String reason,
            String status,
            UUID reviewerId,
            String decisionReason,
            Instant decidedAt,
            Instant createdAt
    ) {
    }

    public record RefundView(
            UUID id,
            UUID paymentId,
            UUID reviewId,
            String provider,
            String providerRefundRef,
            long amountPaise,
            String currency,
            String state,
            String reason,
            UUID journalId,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
