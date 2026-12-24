package com.conversationmarketplace.earnings.contracts;

import java.util.List;
import java.util.UUID;

/** Cross-module contract for reading earnings projections, settling sessions, and allocating payouts. */
public interface EarningsContract {
    record EarningsSummaryView(
            UUID listenerId,
            long grossPaise,
            long adjustmentsPaise,
            long pendingPaise,
            long availablePaise,
            long payoutRequestedPaise,
            long paidPaise,
            long heldPaise,
            long reversedPaise
    ) {
    }

    record EarningAllocationSlice(UUID earningId, long amountPaise) {
    }

    void settleSession(UUID sessionId);

    EarningsSummaryView getEarningsSummary(UUID listenerId);

    void releasePendingToAvailable(UUID earningId, String sourceRef);

    List<EarningAllocationSlice> reserveAvailableForPayout(UUID listenerId, long amountPaise, String sourceRef);

    void markPayoutPaid(List<EarningAllocationSlice> slices, String sourceRef);

    void releasePayoutAllocation(List<EarningAllocationSlice> slices, String sourceRef);
}
