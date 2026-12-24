package com.conversationmarketplace.calling.contracts;

import java.util.Optional;
import java.util.UUID;

/** Cross-module contract for reading finalized session billing inputs and acknowledging settlement. */
public interface CallingContract {
    record SessionSettlementInput(
            UUID sessionId,
            UUID customerId,
            UUID listenerId,
            CallSessionState state,
            long billableMs,
            long paisePerUnit,
            int unitMs,
            long authorizedLimitPaise,
            String ratePolicyVersion,
            String billingPolicyVersion,
            String splitPolicyVersion,
            String currency,
            String evidenceDigest
    ) {
    }

    Optional<SessionSettlementInput> findSessionForSettlement(UUID sessionId);

    boolean isParticipant(UUID sessionId, UUID userId);

    void markSettled(UUID sessionId);
}
