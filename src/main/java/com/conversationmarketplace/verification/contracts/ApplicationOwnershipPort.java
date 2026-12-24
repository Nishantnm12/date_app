package com.conversationmarketplace.verification.contracts;

import java.util.UUID;

/** Optional port implemented by the applications module to verify applicant ownership of an application ID. */
public interface ApplicationOwnershipPort {
    void requireOwnedApplication(UUID userId, UUID applicationId);
}
