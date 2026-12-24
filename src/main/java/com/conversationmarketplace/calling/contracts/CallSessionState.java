package com.conversationmarketplace.calling.contracts;

public enum CallSessionState {
    REQUESTED,
    RINGING,
    ACCEPTED,
    CONNECTING,
    ACTIVE,
    RECONNECTING,
    COMPLETED,
    SETTLED,
    CANCELLED,
    EXPIRED,
    FAILED
}
