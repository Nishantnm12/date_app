package com.conversationmarketplace.identity.application;

import java.time.Instant;
import java.util.UUID;

public final class IdentityViews {
    private IdentityViews() {
    }

    public record OtpRequestResult(
            UUID challengeId,
            String status,
            Instant expiresAt
    ) {
    }

    public record AuthTokenResult(
            String accessToken,
            String refreshToken,
            String scope,
            UUID authSessionId,
            UUID userId,
            boolean mfaVerified
    ) {
    }

    public record AuthSessionView(
            UUID id,
            String deviceRef,
            Instant createdAt,
            Instant lastSeenAt,
            boolean revoked
    ) {
    }

    public record MfaEnrollmentView(
            UUID credentialId,
            String type,
            String base32Secret,
            String otpauthUri
    ) {
    }

    public record MfaChallengeView(
            UUID challengeId,
            Instant expiresAt
    ) {
    }
}
