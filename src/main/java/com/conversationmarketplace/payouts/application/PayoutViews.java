package com.conversationmarketplace.payouts.application;

import com.conversationmarketplace.payouts.contracts.PayoutState;

import java.time.Instant;
import java.util.UUID;

public final class PayoutViews {
    private PayoutViews() {
    }

    public record BeneficiaryView(
            UUID id,
            UUID listenerId,
            String provider,
            String maskedDestination,
            String identityStatus,
            String bankUpiStatus,
            String taxCheckStatus,
            boolean fullyVerified,
            Instant verifiedAt,
            Instant createdAt
    ) {
    }

    public record PayoutTermsView(
            UUID id,
            String version,
            long thresholdPaise,
            String frequency,
            String deductionPolicyRef,
            String cutoffPolicyRef,
            Instant effectiveAt,
            boolean acknowledgedByCaller
    ) {
    }

    public record PayoutHoldView(
            UUID id,
            UUID listenerId,
            UUID caseId,
            String reason,
            String ruleVersion,
            boolean active,
            Instant startsAt,
            Instant endsAt,
            Instant createdAt
    ) {
    }

    public record PayoutRequestView(
            UUID id,
            UUID listenerId,
            UUID beneficiaryId,
            long amountPaise,
            String currency,
            PayoutState state,
            String provider,
            String latestTransferRef,
            String decisionReason,
            UUID reserveJournalId,
            UUID settlementJournalId,
            UUID reversalJournalId,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record PayoutWebhookAckView(
            String provider,
            String providerEventId,
            String status
    ) {
    }
}
