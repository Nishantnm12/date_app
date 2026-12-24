package com.conversationmarketplace.platform.contracts;

import java.util.Optional;

/** Accessor for the current authenticated principal without leaking Spring Security internals. */
public interface SecurityPrincipalAccessor {
    Optional<AuthenticatedPrincipal> currentPrincipal();

    AuthenticatedPrincipal requirePrincipal();
}
