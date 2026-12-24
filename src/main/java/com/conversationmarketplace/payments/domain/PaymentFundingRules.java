package com.conversationmarketplace.payments.domain;

/** Pure domain invariants for funding reservations and no-negative-balance budget fences. */
public final class PaymentFundingRules {
    private PaymentFundingRules() {
    }

    public static void validateOrderAmount(long amountPaise) {
        if (amountPaise <= 0L) {
            throw new IllegalArgumentException("NON_POSITIVE_PAYMENT_AMOUNT");
        }
    }

    public static long boundChargeByFence(long computedChargePaise, long ceilingPaise) {
        if (computedChargePaise < 0L || ceilingPaise < 0L) {
            throw new IllegalArgumentException("NEGATIVE_AMOUNT_FORBIDDEN");
        }
        return Math.min(computedChargePaise, ceilingPaise);
    }

    public static long remainingCeiling(long ceilingPaise, long consumedPaise, long releasedPaise) {
        return Math.max(0L, Math.subtractExact(ceilingPaise, Math.addExact(consumedPaise, releasedPaise)));
    }

    public static long validateCumulativeRefund(
            long paymentAmountPaise,
            long alreadyReservedOrSucceededPaise,
            long requestedRefundPaise) {
        if (requestedRefundPaise <= 0L) {
            throw new IllegalArgumentException("NON_POSITIVE_REFUND_AMOUNT");
        }
        if (paymentAmountPaise <= 0L || alreadyReservedOrSucceededPaise < 0L) {
            throw new IllegalArgumentException("INVALID_REFUND_STATE");
        }
        long cumulative = Math.addExact(alreadyReservedOrSucceededPaise, requestedRefundPaise);
        if (cumulative > paymentAmountPaise) {
            throw new IllegalArgumentException("REFUND_EXCEEDS_PAYMENT_AMOUNT");
        }
        return cumulative;
    }
}
