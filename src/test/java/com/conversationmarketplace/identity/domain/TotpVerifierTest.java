package com.conversationmarketplace.identity.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpVerifierTest {
    @Test
    void base32RoundTripAndTotpVerification() {
        byte[] raw = "12345678901234567890".getBytes();
        String base32 = TotpVerifier.encodeBase32(raw);
        assertThat(TotpVerifier.decodeBase32(base32)).isEqualTo(raw);

        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        String code = TotpVerifier.generateForStep(raw, now.getEpochSecond() / 30L);
        assertThat(TotpVerifier.verifyCode(base32, code, now)).isTrue();
        assertThat(TotpVerifier.verifyCode(base32, code, now.plusSeconds(30))).isTrue();
        assertThat(TotpVerifier.verifyCode(base32, "000000", now)).isFalse();
        assertThat(TotpVerifier.verifyCode(base32, "bad", now)).isFalse();
    }
}
