package com.conversationmarketplace.verification.domain;

import com.conversationmarketplace.verification.contracts.VerificationStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationRulesTest {
    @Test
    void expiredOrUnderageVerificationIsNeverValid() {
        Instant now = Instant.parse("2026-12-25T00:00:00Z");
        assertThat(VerificationRules.isVerifiedAndValid(VerificationStatus.VERIFIED, true, now.plusSeconds(60), now)).isTrue();
        assertThat(VerificationRules.isVerifiedAndValid(VerificationStatus.VERIFIED, true, now.minusSeconds(1), now)).isFalse();
        assertThat(VerificationRules.effectiveStatus(VerificationStatus.VERIFIED, now.minusSeconds(1), now)).isEqualTo(VerificationStatus.EXPIRED);
        assertThat(VerificationRules.isVerifiedAndValid(VerificationStatus.VERIFIED, false, now.plusSeconds(60), now)).isFalse();
        assertThat(VerificationRules.isVerifiedAndValid(VerificationStatus.FAILED, true, null, now)).isFalse();
        assertThat(VerificationRules.isVerifiedAndValid(VerificationStatus.PENDING, true, null, now)).isFalse();
    }
}
