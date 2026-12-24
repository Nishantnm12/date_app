package com.conversationmarketplace.payments.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentFundingRulesTest {
    @Test
    void budgetFenceNeverAllowsChargeAboveCeilingOrNegativeValues() {
        assertThat(PaymentFundingRules.boundChargeByFence(450L, 1000L)).isEqualTo(450L);
        assertThat(PaymentFundingRules.boundChargeByFence(1200L, 1000L)).isEqualTo(1000L);
        assertThat(PaymentFundingRules.remainingCeiling(1000L, 400L, 100L)).isEqualTo(500L);
        assertThat(PaymentFundingRules.remainingCeiling(1000L, 900L, 200L)).isZero();
        assertThatThrownBy(() -> PaymentFundingRules.validateOrderAmount(0L))
                .hasMessage("NON_POSITIVE_PAYMENT_AMOUNT");
    }

    @Test
    void cumulativeRefundRespectsPaymentBounds() {
        assertThat(PaymentFundingRules.validateCumulativeRefund(1000L, 400L, 600L)).isEqualTo(1000L);
        assertThatThrownBy(() -> PaymentFundingRules.validateCumulativeRefund(1000L, 600L, 500L))
                .hasMessage("REFUND_EXCEEDS_PAYMENT_AMOUNT");
        assertThatThrownBy(() -> PaymentFundingRules.validateCumulativeRefund(1000L, 0L, 0L))
                .hasMessage("NON_POSITIVE_REFUND_AMOUNT");
    }
}
