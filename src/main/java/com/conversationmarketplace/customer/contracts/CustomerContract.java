package com.conversationmarketplace.customer.contracts;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Cross-module contract for reading customer preferences and repeat-listener signals. */
public interface CustomerContract {
    Optional<CustomerPreferenceSnapshot> findPreferences(UUID customerId);

    boolean hasCompletePreferences(UUID customerId);

    Set<UUID> findRepeatListenerIds(UUID customerId);
}
