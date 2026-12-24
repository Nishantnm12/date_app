package com.conversationmarketplace.users.contracts;

import java.time.Instant;
import java.util.UUID;

/** Non-sensitive user account state exposed across module boundaries. */
public record UserSnapshot(
        UUID id,
        AccountState accountState,
        AdultStatus adultStatus,
        long eligibilityVersion,
        String displayName,
        String locale,
        boolean requiredPoliciesAccepted,
        Instant createdAt
) {
    public boolean isMarketplaceEligible() {
        return accountState == AccountState.ACTIVE
                && adultStatus.isAdultEligible()
                && requiredPoliciesAccepted;
    }
}
