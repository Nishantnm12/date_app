package com.conversationmarketplace.users.domain;

import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.AdultStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserAccountRulesTest {
    @Test
    void onboardingCompletionRequiresOnboardingStateAdultAndPolicies() {
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ONBOARDING, AdultStatus.ATTESTED, true)).isTrue();
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ONBOARDING, AdultStatus.VERIFIED, true)).isTrue();
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ONBOARDING, AdultStatus.UNKNOWN, true)).isFalse();
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ONBOARDING, AdultStatus.REJECTED, true)).isFalse();
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ONBOARDING, AdultStatus.ATTESTED, false)).isFalse();
        assertThat(UserAccountRules.canCompleteOnboarding(AccountState.ACTIVE, AdultStatus.ATTESTED, true)).isFalse();
    }

    @Test
    void deletionCannotBeRequestedTwice() {
        assertThat(UserAccountRules.canRequestDeletion(AccountState.ACTIVE)).isTrue();
        assertThat(UserAccountRules.canRequestDeletion(AccountState.PENDING_DELETION)).isFalse();
        assertThat(UserAccountRules.canRequestDeletion(AccountState.DELETED)).isFalse();
    }
}
