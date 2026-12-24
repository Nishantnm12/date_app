package com.conversationmarketplace.payouts.domain;

import com.conversationmarketplace.payouts.contracts.PayoutState;

/** Pure domain rules for payout eligibility, state transitions, and irreversible outcomes. */
public final class PayoutRules {
    private PayoutRules() {
    }

    public static void validateRequestAmount(long amountPaise, long minThresholdPaise) {
        if (amountPaise <= 0L) {
            throw new IllegalArgumentException("NON_POSITIVE_PAYOUT_AMOUNT");
        }
        if (amountPaise < minThresholdPaise) {
            throw new IllegalArgumentException("BELOW_PAYOUT_THRESHOLD");
        }
    }

    public static boolean isTerminalState(PayoutState state) {
        return state == PayoutState.PAID || state == PayoutState.FAILED || state == PayoutState.CANCELLED;
    }

    public static boolean canAcceptAdminDecision(PayoutState state) {
        return state == PayoutState.REQUESTED || state == PayoutState.HELD;
    }

    public static boolean canStartNewAttempt(PayoutState state) {
        return state == PayoutState.REQUESTED || state == PayoutState.APPROVED;
    }

    public static boolean canApplyLateWebhookOutcome(PayoutState current) {
        return current == PayoutState.DISPATCHING || current == PayoutState.UNKNOWN;
    }
}
