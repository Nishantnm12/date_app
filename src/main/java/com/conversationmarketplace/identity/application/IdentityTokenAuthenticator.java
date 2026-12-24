package com.conversationmarketplace.identity.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.BearerTokenAuthenticator;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

@Service
public class IdentityTokenAuthenticator implements BearerTokenAuthenticator {
    private final JwtCodec jwtCodec;
    private final UserAccountContract userAccountContract;
    private final AuthSessionJpaRepository sessionRepository;
    private final RoleAuthorizationContract roleAuthorizationContract;

    public IdentityTokenAuthenticator(
            JwtCodec jwtCodec,
            UserAccountContract userAccountContract,
            AuthSessionJpaRepository sessionRepository,
            RoleAuthorizationContract roleAuthorizationContract) {
        this.jwtCodec = jwtCodec;
        this.userAccountContract = userAccountContract;
        this.sessionRepository = sessionRepository;
        this.roleAuthorizationContract = roleAuthorizationContract;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AuthenticatedPrincipal> authenticate(String rawBearerToken) {
        var parsedOpt = jwtCodec.parseAndVerify(rawBearerToken);
        if (parsedOpt.isEmpty()) {
            return Optional.empty();
        }
        JwtCodec.TokenClaims claims = parsedOpt.get();
        Optional<UserSnapshot> userOpt = userAccountContract.findById(claims.userId());
        if (userOpt.isEmpty()) {
            return Optional.empty();
        }
        UserSnapshot user = userOpt.get();
        if (user.eligibilityVersion() != claims.eligibilityVersion()) {
            return Optional.empty();
        }
        if (user.accountState() == AccountState.SUSPENDED
                || user.accountState() == AccountState.PENDING_DELETION
                || user.accountState() == AccountState.DELETED) {
            return Optional.empty();
        }
        Optional<AuthSessionEntity> sessionOpt = sessionRepository.findById(claims.authSessionId());
        if (sessionOpt.isEmpty() || sessionOpt.get().isRevoked() || !sessionOpt.get().getUserId().equals(user.id())) {
            return Optional.empty();
        }
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(claims.scope())) {
            if (user.accountState() != AccountState.ONBOARDING && user.accountState() != AccountState.ACTIVE) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedPrincipal(
                    user.id(), claims.authSessionId(), user.eligibilityVersion(),
                    claims.scope(), false, Set.of()));
        }
        if (!user.isMarketplaceEligible()) {
            return Optional.empty();
        }
        Set<String> permissions = roleAuthorizationContract.resolvePermissions(user.id());
        return Optional.of(new AuthenticatedPrincipal(
                user.id(), claims.authSessionId(), user.eligibilityVersion(),
                claims.scope(), claims.mfaVerified(), permissions));
    }
}
