package com.conversationmarketplace.administration.contracts;

import java.util.Set;
import java.util.UUID;

/** Cross-module contract for resolving persisted roles and permissions. */
public interface RoleAuthorizationContract {
    Set<String> resolvePermissions(UUID userId);

    Set<String> resolveRoleCodes(UUID userId);

    boolean hasStaffRole(UUID userId);

    void assignDefaultCustomerRole(UUID userId);

    void grantListenerRoleOnApproval(UUID reviewerId, UUID listenerUserId, UUID applicationId);

    void revokeListenerRoleOnSuspension(UUID actorId, UUID listenerUserId, String reason);
}
