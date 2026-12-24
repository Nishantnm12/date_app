package com.conversationmarketplace.earnings.domain;

import java.math.BigInteger;

/** Pure deterministic integer-paise billing and earnings split calculator. */
public final class EarningsCalculationRules {
    public static final String CALCULATION_VERSION = "v1-exact-pro-rata";
    public static final int DEFAULT_LISTENER_SHARE_BPS = 7000;
    public static final int DEFAULT_TAX_BPS = 1800;

    private EarningsCalculationRules() {
    }

    public record Split(long grossPaise, long listenerPaise, long platformFeePaise, long taxPaise) {
    }

    public static long computeBoundedChargePaise(
            long billableMs,
            long paisePerUnit,
            int unitMs,
            long authorizedLimitPaise) {
        if (billableMs <= 0L || paisePerUnit <= 0L) {
            return 0L;
        }
        if (unitMs <= 0 || authorizedLimitPaise < 0L) {
            throw new IllegalArgumentException("INVALID_RATE_CONFIGURATION");
        }
        long rawCharge = BigInteger.valueOf(billableMs)
                .multiply(BigInteger.valueOf(paisePerUnit))
                .divide(BigInteger.valueOf(unitMs))
                .longValueExact();
        return Math.min(rawCharge, authorizedLimitPaise);
    }

    public static Split allocate(long grossPaise, int listenerShareBps, int taxBps) {
        if (grossPaise < 0L || listenerShareBps < 0 || taxBps < 0 || listenerShareBps + taxBps > 10_000) {
            throw new IllegalArgumentException("INVALID_SPLIT_PARAMETERS");
        }
        if (grossPaise == 0L) {
            return new Split(0L, 0L, 0L, 0L);
        }
        long listenerPaise = Math.multiplyExact(grossPaise, listenerShareBps) / 10_000L;
        long taxPaise = Math.multiplyExact(grossPaise, taxBps) / 10_000L;
        long platformPaise = Math.subtractExact(grossPaise, Math.addExact(listenerPaise, taxPaise));
        return new Split(grossPaise, listenerPaise, platformPaise, taxPaise);
    }
}
