package com.conversationmarketplace.identity.application;

import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserAccountStateChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Revokes active sessions and refresh tokens synchronously when an account is restricted or pending deletion. */
@Component
class AccountStateRevocationListener {
    private final AuthService authService;

    AccountStateRevocationListener(AuthService authService) {
        this.authService = authService;
    }

    @EventListener
    public void onAccountStateChanged(UserAccountStateChangedEvent event) {
        if (event.newState() == AccountState.SUSPENDED
                || event.newState() == AccountState.PENDING_DELETION
                || event.newState() == AccountState.DELETED) {
            authService.revokeAllSessionsOnAccountRestriction(event.userId(), event.occurredAt());
        }
    }
}
