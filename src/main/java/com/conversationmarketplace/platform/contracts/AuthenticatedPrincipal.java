package com.conversationmarketplace.platform.contracts;

import java.util.Set;
import java.util.UUID;

/** Authenticated caller metadata carried in the security context. */
public record AuthenticatedPrincipal(
        UUID userId,
        UUID authSessionId,
        long eligibilityVersion,
        String scope,
        boolean mfaVerified,
        Set<String> permissions
) {
    public static final String SCOPE_ONBOARDING = "ONBOARDING";
    public static final String SCOPE_MARKETPLACE = "MARKETPLACE";
    public static final String SCOPE_STAFF = "STAFF";

    public AuthenticatedPrincipal {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }
}
