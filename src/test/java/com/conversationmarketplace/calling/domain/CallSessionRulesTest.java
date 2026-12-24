package com.conversationmarketplace.calling.domain;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CallSessionRulesTest {
    @Test
    void enforcesStateGraphTokenMintingAndConservativeBillableMs() {
        assertThat(CallSessionRules.canTransition(CallSessionState.REQUESTED, CallSessionState.RINGING)).isTrue();
        assertThat(CallSessionRules.canTransition(CallSessionState.REQUESTED, CallSessionState.EXPIRED)).isFalse();
        assertThat(CallSessionRules.canTransition(CallSessionState.RINGING, CallSessionState.ACCEPTED)).isTrue();
        assertThat(CallSessionRules.canTransition(CallSessionState.CONNECTING, CallSessionState.ACTIVE)).isTrue();
        assertThat(CallSessionRules.canTransition(CallSessionState.ACTIVE, CallSessionState.RECONNECTING)).isTrue();
        assertThat(CallSessionRules.canTransition(CallSessionState.COMPLETED, CallSessionState.SETTLED)).isTrue();
        assertThatThrownBy(() -> CallSessionRules.assertTransition(CallSessionState.CANCELLED, CallSessionState.ACTIVE))
                .isInstanceOf(IllegalStateException.class);

        assertThat(CallSessionRules.canMintRtcToken(CallSessionState.REQUESTED)).isFalse();
        assertThat(CallSessionRules.canMintRtcToken(CallSessionState.RINGING)).isFalse();
        assertThat(CallSessionRules.canMintRtcToken(CallSessionState.CONNECTING)).isTrue();
        assertThat(CallSessionRules.canMintRtcToken(CallSessionState.ACTIVE)).isTrue();
        assertThat(CallSessionRules.canMintRtcToken(CallSessionState.COMPLETED)).isFalse();

        Instant t0 = Instant.parse("2026-12-25T00:00:00Z");
        var ivs = List.of(
                new CallSessionRules.Interval(t0, t0.plusSeconds(60)),
                new CallSessionRules.Interval(t0.plusSeconds(75), t0.plusSeconds(105)));
        assertThat(CallSessionRules.computeBillableMs(CallSessionState.COMPLETED, ivs)).isEqualTo(90_000L);
        assertThat(CallSessionRules.computeBillableMs(CallSessionState.FAILED, ivs)).isZero();
        assertThat(CallSessionRules.computeBillableMs(CallSessionState.CANCELLED, ivs)).isZero();
    }
}
