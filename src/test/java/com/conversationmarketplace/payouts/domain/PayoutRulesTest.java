package com.conversationmarketplace.payouts.domain;

import com.conversationmarketplace.payouts.contracts.PayoutState;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PayoutRulesTest {

    @Test
    void validatesThresholdAndPositiveAmounts() {
        PayoutRules.validateRequestAmount(1000L, 500L);
        assertThatThrownBy(() -> PayoutRules.validateRequestAmount(0L, 500L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PayoutRules.validateRequestAmount(499L, 500L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enforcesStateLifecycleInvariants() {
        assertThat(PayoutRules.canAcceptAdminDecision(PayoutState.REQUESTED)).isTrue();
        assertThat(PayoutRules.canAcceptAdminDecision(PayoutState.HELD)).isTrue();
        assertThat(PayoutRules.canAcceptAdminDecision(PayoutState.UNKNOWN)).isFalse();
        assertThat(PayoutRules.canAcceptAdminDecision(PayoutState.PAID)).isFalse();

        assertThat(PayoutRules.isTerminalState(PayoutState.PAID)).isTrue();
        assertThat(PayoutRules.isTerminalState(PayoutState.UNKNOWN)).isFalse();
        assertThat(PayoutRules.canApplyLateWebhookOutcome(PayoutState.UNKNOWN)).isTrue();
        assertThat(PayoutRules.canApplyLateWebhookOutcome(PayoutState.PAID)).isFalse();
    }
}
