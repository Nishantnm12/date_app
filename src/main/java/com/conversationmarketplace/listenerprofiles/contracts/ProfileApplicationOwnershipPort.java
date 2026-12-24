package com.conversationmarketplace.listenerprofiles.contracts;

import java.util.UUID;

/** Optional port implemented by applications to check ownership of an application ID. */
public interface ProfileApplicationOwnershipPort {
    void requireOwnedApplication(UUID userId, UUID applicationId);
}
