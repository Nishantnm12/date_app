package com.conversationmarketplace.verification.contracts;

import java.time.Instant;
import java.util.UUID;

/** Minimal KYC verification views; raw identity documents are never stored or exposed. */
public final class VerificationViews {
    private VerificationViews() {
    }

    public record VerificationSessionView(
            UUID id,
            UUID applicationId,
            String provider,
            String providerReference,
            String hostedSessionUrl,
            VerificationStatus status,
            boolean ageOver18,
            Instant verifiedAt,
            Instant expiresAt,
            String reasonCode
    ) {
    }
}
