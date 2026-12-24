package com.conversationmarketplace.administration.application;

import com.conversationmarketplace.administration.contracts.AdminPermissions;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class AdminUserQueryService {
    private final UserAccountContract userAccountContract;
    private final EventOutbox outbox;
    private final SensitiveDataProtector dataProtector;
    private final Clock clock = Clock.systemUTC();

    public AdminUserQueryService(
            UserAccountContract userAccountContract,
            EventOutbox outbox,
            SensitiveDataProtector dataProtector) {
        this.userAccountContract = userAccountContract;
        this.outbox = outbox;
        this.dataProtector = dataProtector;
    }

    @Transactional
    public List<UserSnapshot> searchUsers(
            AuthenticatedPrincipal actor,
            String phoneOrNull,
            AccountState stateOrNull,
            int page,
            int size) {
        if (!actor.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        if (phoneOrNull != null && !phoneOrNull.isBlank()) {
            if (!actor.hasPermission(AdminPermissions.USER_PHONE_READ)) {
                throw new ApiProblemException(403, "PHONE_SEARCH_FORBIDDEN", "Phone search requires user.phone.read permission.");
            }
            String normalized = dataProtector.normalizeE164(phoneOrNull);
            String phoneDigest = dataProtector.lookupDigest(normalized);
            outbox.append(new OutboxEvent(
                    UUID.randomUUID(),
                    "admin_access",
                    actor.userId(),
                    "admin.user_phone_searched",
                    "{\"phoneDigest\":\"" + phoneDigest + "\"}",
                    clock.instant()));
            return userAccountContract.searchUsers(normalized, stateOrNull, page, size);
        }
        return userAccountContract.searchUsers(null, stateOrNull, page, size);
    }

    @Transactional(readOnly = true)
    public UserSnapshot getUser(AuthenticatedPrincipal actor, UUID userId) {
        if (!actor.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
    }
}
