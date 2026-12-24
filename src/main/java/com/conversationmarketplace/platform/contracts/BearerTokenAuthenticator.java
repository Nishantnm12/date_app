package com.conversationmarketplace.platform.contracts;

import java.util.Optional;

/** Contract implemented by the identity module to authenticate Bearer JWTs. */
public interface BearerTokenAuthenticator {
    Optional<AuthenticatedPrincipal> authenticate(String rawBearerToken);
}
