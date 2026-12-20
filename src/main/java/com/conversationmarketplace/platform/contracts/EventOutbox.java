package com.conversationmarketplace.platform.contracts;

import com.conversationmarketplace.platform.contracts.OutboxEvent;

public interface EventOutbox {
    /** Append inside the caller's existing business transaction; duplicate IDs are rejected. */
    void append(OutboxEvent event);
}
