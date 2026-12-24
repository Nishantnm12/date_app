package com.conversationmarketplace.users.contracts;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Cross-module contract for user account lookup and security-epoch updates. */
public interface UserAccountContract {
    UserSnapshot findOrCreateOnboardingUser(String normalizedE164Phone);

    Optional<UserSnapshot> findById(UUID userId);

    Optional<UserSnapshot> findByPhone(String normalizedE164Phone);

    long incrementEligibilityVersion(UUID userId);

    void suspendUserAccount(UUID userId, String reason);

    void reactivateUserAccount(UUID userId, String reason);

    List<UserSnapshot> searchUsers(String normalizedE164PhoneOrNull, AccountState stateOrNull, int page, int size);
}
