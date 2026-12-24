package com.conversationmarketplace.calling.domain;

import com.conversationmarketplace.calling.contracts.CallSessionState;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure domain state machine and trusted interval calculator for 1:1 audio sessions. */
public final class CallSessionRules {
    private static final Map<CallSessionState, Set<CallSessionState>> ALLOWED_TRANSITIONS = new EnumMap<>(CallSessionState.class);

    static {
        ALLOWED_TRANSITIONS.put(CallSessionState.REQUESTED,
                Set.of(CallSessionState.RINGING, CallSessionState.CANCELLED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.RINGING,
                Set.of(CallSessionState.ACCEPTED, CallSessionState.CANCELLED, CallSessionState.EXPIRED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.ACCEPTED,
                Set.of(CallSessionState.CONNECTING, CallSessionState.CANCELLED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.CONNECTING,
                Set.of(CallSessionState.ACTIVE, CallSessionState.CANCELLED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.ACTIVE,
                Set.of(CallSessionState.RECONNECTING, CallSessionState.COMPLETED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.RECONNECTING,
                Set.of(CallSessionState.ACTIVE, CallSessionState.COMPLETED, CallSessionState.FAILED));
        ALLOWED_TRANSITIONS.put(CallSessionState.COMPLETED,
                Set.of(CallSessionState.SETTLED));
        ALLOWED_TRANSITIONS.put(CallSessionState.SETTLED, Set.of());
        ALLOWED_TRANSITIONS.put(CallSessionState.CANCELLED, Set.of());
        ALLOWED_TRANSITIONS.put(CallSessionState.EXPIRED, Set.of());
        ALLOWED_TRANSITIONS.put(CallSessionState.FAILED, Set.of());
    }

    private CallSessionRules() {
    }

    public record Interval(Instant startAt, Instant endAt) {
    }

    public static boolean canTransition(CallSessionState from, CallSessionState to) {
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void assertTransition(CallSessionState from, CallSessionState to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("INVALID_SESSION_TRANSITION:" + from + "->" + to);
        }
    }

    public static boolean canMintRtcToken(CallSessionState state) {
        return state == CallSessionState.CONNECTING
                || state == CallSessionState.ACTIVE
                || state == CallSessionState.RECONNECTING;
    }

    public static boolean isTerminal(CallSessionState state) {
        return state == CallSessionState.COMPLETED
                || state == CallSessionState.SETTLED
                || state == CallSessionState.CANCELLED
                || state == CallSessionState.EXPIRED
                || state == CallSessionState.FAILED;
    }

    /**
     * C01/C03 conservative invariant: only COMPLETED calls with closed two-party connected intervals
     * yield positive billable milliseconds; failed, cancelled, expired, or unconnected calls yield 0.
     */
    public static long computeBillableMs(CallSessionState state, List<Interval> intervals) {
        if (state != CallSessionState.COMPLETED && state != CallSessionState.SETTLED) {
            return 0L;
        }
        long total = 0L;
        for (Interval iv : intervals) {
            if (iv.startAt() != null && iv.endAt() != null && iv.endAt().isAfter(iv.startAt())) {
                total = Math.addExact(total, Duration.between(iv.startAt(), iv.endAt()).toMillis());
            }
        }
        return total;
    }
}
