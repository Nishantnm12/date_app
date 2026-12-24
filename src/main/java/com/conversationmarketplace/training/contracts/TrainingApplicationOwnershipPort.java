package com.conversationmarketplace.training.contracts;

import java.util.UUID;

/** Optional port implemented by applications to verify applicant ownership of an application ID. */
public interface TrainingApplicationOwnershipPort {
    void requireOwnedApplication(UUID userId, UUID applicationId);
}
