package com.conversationmarketplace.verification.domain;

import com.conversationmarketplace.verification.contracts.VerificationStatus;

import java.time.Instant;

/** Pure domain rules for KYC/age verification validity and expiry. */
public final class VerificationRules {
    private VerificationRules() {
    }

    public static VerificationStatus effectiveStatus(VerificationStatus stored, Instant expiresAt, Instant now) {
        if (stored == VerificationStatus.VERIFIED && expiresAt != null && !expiresAt.isAfter(now)) {
            return VerificationStatus.EXPIRED;
        }
        return stored;
    }

    public static boolean isVerifiedAndValid(VerificationStatus stored, boolean ageOver18, Instant expiresAt, Instant now) {
        return effectiveStatus(stored, expiresAt, now) == VerificationStatus.VERIFIED && ageOver18;
    }
}
