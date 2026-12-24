package com.conversationmarketplace.administration.domain;

import java.util.UUID;

/** Pure RBAC invariants: no self-elevation, no generic listener capability grant, reason required. */
public final class RbacRules {
    public static final String ROLE_LISTENER = "LISTENER";
    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    private RbacRules() {
    }

    public static void validateGrant(UUID actorId, UUID targetUserId, String roleCode, String reason) {
        if (actorId != null && actorId.equals(targetUserId)) {
            throw new IllegalArgumentException("SELF_GRANT_FORBIDDEN");
        }
        if (ROLE_LISTENER.equals(roleCode)) {
            throw new IllegalArgumentException("LISTENER_ROLE_REQUIRES_APPROVAL_WORKFLOW");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("REASON_REQUIRED");
        }
    }

    public static void validateRevocation(UUID actorId, UUID targetUserId, String roleCode, String reason) {
        if (actorId != null && actorId.equals(targetUserId)) {
            throw new IllegalArgumentException("SELF_REVOCATION_FORBIDDEN");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("REASON_REQUIRED");
        }
    }
}
