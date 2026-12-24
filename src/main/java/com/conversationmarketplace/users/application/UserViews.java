package com.conversationmarketplace.users.application;

import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.AdultStatus;
import com.conversationmarketplace.users.contracts.PolicyKind;

import java.time.Instant;
import java.util.UUID;

public final class UserViews {
    private UserViews() {
    }

    public record PolicyView(
            UUID id,
            PolicyKind kind,
            String version,
            String title,
            String contentDigest,
            Instant effectiveAt,
            boolean active
    ) {
    }

    public record ConsentView(
            UUID id,
            PolicyKind kind,
            String version,
            Instant acceptedAt
    ) {
    }

    public record ProfileView(
            UUID id,
            AccountState accountState,
            AdultStatus adultStatus,
            long eligibilityVersion,
            String displayName,
            String locale,
            boolean requiredPoliciesAccepted,
            Instant createdAt
    ) {
    }

    public record DeletionRequestView(
            UUID id,
            String status,
            String source,
            String legalHoldReason,
            Instant requestedAt,
            Instant verifiedAt,
            Instant scheduledErasureAt,
            Instant completedAt
    ) {
    }
}
