package com.conversationmarketplace.users.domain;

import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.AdultStatus;

/** Pure domain rules for user onboarding, profile updates, and deletion eligibility. */
public final class UserAccountRules {
    private UserAccountRules() {
    }

    public static boolean canAttestAdult(AccountState state, AdultStatus currentAdultStatus) {
        return state == AccountState.ONBOARDING && currentAdultStatus != AdultStatus.REJECTED;
    }

    public static boolean canCompleteOnboarding(
            AccountState state,
            AdultStatus adultStatus,
            boolean requiredPoliciesAccepted) {
        return state == AccountState.ONBOARDING
                && adultStatus.isAdultEligible()
                && requiredPoliciesAccepted;
    }

    public static boolean canUpdateProfile(AccountState state) {
        return state == AccountState.ONBOARDING || state == AccountState.ACTIVE;
    }

    public static boolean canRequestDeletion(AccountState state) {
        return state != AccountState.PENDING_DELETION && state != AccountState.DELETED;
    }
}
