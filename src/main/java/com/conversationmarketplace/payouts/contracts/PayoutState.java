package com.conversationmarketplace.payouts.contracts;

public enum PayoutState {
    REQUESTED,
    APPROVED,
    DISPATCHING,
    PAID,
    FAILED,
    CANCELLED,
    HELD,
    UNKNOWN
}
