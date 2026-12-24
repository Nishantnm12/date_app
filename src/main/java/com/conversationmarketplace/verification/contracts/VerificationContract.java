package com.conversationmarketplace.verification.contracts;

import java.time.Instant;
import java.util.UUID;

/** Cross-module contract for listener KYC/age verification status and provider initiation. */
public interface VerificationContract {
    VerificationViews.VerificationSessionView initiateVerification(UUID userId, UUID applicationId, String providerOrNull);

    VerificationViews.VerificationSessionView getForApplicant(UUID userId, UUID applicationId);

    VerificationViews.VerificationSessionView getForReviewer(UUID applicationId);

    boolean isApplicationVerified(UUID applicationId, Instant at);

    boolean isUserVerified(UUID userId, Instant at);
}
