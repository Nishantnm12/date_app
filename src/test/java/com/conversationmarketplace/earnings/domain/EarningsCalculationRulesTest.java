package com.conversationmarketplace.earnings.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EarningsCalculationRulesTest {

    @Test
    void computesZeroChargeForZeroBillableOrZeroRate() {
        assertThat(EarningsCalculationRules.computeBoundedChargePaise(0L, 6000L, 60_000, 10_000L)).isZero();
        assertThat(EarningsCalculationRules.computeBoundedChargePaise(60_000L, 0L, 60_000, 10_000L)).isZero();
    }

    @Test
    void computesExactProRataAndBoundsByAuthorizedLimit() {
        // 30s at 6000 paise/min = 3000 paise
        assertThat(EarningsCalculationRules.computeBoundedChargePaise(30_000L, 6000L, 60_000, 10_000L))
                .isEqualTo(3000L);

        // 120s at 6000 paise/min = 12000 paise, bounded by 5000 authorized ceiling
        assertThat(EarningsCalculationRules.computeBoundedChargePaise(120_000L, 6000L, 60_000, 5000L))
                .isEqualTo(5000L);
    }

    @Test
    void allocatesExactConservationSplit() {
        EarningsCalculationRules.Split split = EarningsCalculationRules.allocate(
                10_000L,
                EarningsCalculationRules.DEFAULT_LISTENER_SHARE_BPS,
                EarningsCalculationRules.DEFAULT_TAX_BPS);
        assertThat(split.listenerPaise()).isEqualTo(7_000L);
        assertThat(split.taxPaise()).isEqualTo(1_800L);
        assertThat(split.platformFeePaise()).isEqualTo(1_200L);
        assertThat(split.listenerPaise() + split.platformFeePaise() + split.taxPaise())
                .isEqualTo(split.grossPaise());

        // Odd amount conserves every single paisa without rounding drift
        EarningsCalculationRules.Split odd = EarningsCalculationRules.allocate(1L, 7000, 1800);
        assertThat(odd.listenerPaise() + odd.platformFeePaise() + odd.taxPaise()).isEqualTo(1L);
    }

    @Test
    void rejectsInvalidInputs() {
        assertThatThrownBy(() -> EarningsCalculationRules.computeBoundedChargePaise(1000L, 600L, 0, 1000L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EarningsCalculationRules.allocate(1000L, 9000, 2000))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
