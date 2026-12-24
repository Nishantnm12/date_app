package com.conversationmarketplace.users.contracts;

import java.time.Instant;
import java.util.UUID;

/** Domain integration event emitted when a user's account lifecycle state changes. */
public record UserAccountStateChangedEvent(
        UUID userId,
        AccountState previousState,
        AccountState newState,
        Instant occurredAt
) {
}
