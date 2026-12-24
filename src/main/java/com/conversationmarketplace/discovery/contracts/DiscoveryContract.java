package com.conversationmarketplace.discovery.contracts;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Cross-module contract for validating whether a listener is discoverable and eligible for a customer. */
public interface DiscoveryContract {
    Optional<PublicListenerCard> findEligibleListener(UUID customerId, UUID listenerId, Instant at);
}
