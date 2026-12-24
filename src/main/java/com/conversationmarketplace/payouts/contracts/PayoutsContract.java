package com.conversationmarketplace.payouts.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Cross-module contract for reconciliation reads and justified safety payout holds. */
public interface PayoutsContract {
    record ReconciliationPayoutView(
            UUID payoutId,
            UUID listenerId,
            String provider,
            String transferRef,
            long amountPaise,
            String currency,
            PayoutState state,
            Instant createdAt
    ) {
    }

    List<ReconciliationPayoutView> listProviderPayouts(String provider, Instant from, Instant to);

    UUID placeSafetyHold(UUID actorId, UUID listenerId, UUID caseId, String ruleVersion, String reason, Instant endsAtOrNull);
}
