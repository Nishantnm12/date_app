package com.conversationmarketplace.earnings.application;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import com.conversationmarketplace.earnings.contracts.EarningState;

import java.time.Instant;
import java.util.UUID;

public final class EarningsViews {
    private EarningsViews() {
    }

    public record EarningView(
            UUID earningId,
            UUID settlementId,
            UUID sessionId,
            UUID listenerId,
            UUID journalId,
            long grossPaise,
            long platformFeePaise,
            long taxPaise,
            long netEarningPaise,
            String ratePolicyVersion,
            String calculationVersion,
            EarningState state,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record SessionReceiptView(
            UUID sessionId,
            UUID settlementId,
            UUID journalId,
            CallSessionState sessionState,
            long billableMs,
            long chargePaise,
            long paisePerUnit,
            int unitMs,
            long authorizedLimitPaise,
            String currency,
            String ratePolicyVersion,
            String calculationVersion,
            String evidenceDigest
    ) {
    }
}
