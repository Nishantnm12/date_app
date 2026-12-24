package com.conversationmarketplace.safety.domain;

import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.RestrictionStatus;

import java.time.Instant;
import java.util.UUID;

/** Pure domain rules for safety restrictions, calling blocks, and account suspension triggers. */
public final class SafetyRestrictionRules {
    private SafetyRestrictionRules() {
    }

    public static void validateApply(
            UUID actorId,
            UUID targetUserId,
            RestrictionScope scope,
            Instant startsAt,
            Instant endsAtOrNull,
            String reason) {
        if (actorId.equals(targetUserId)) {
            throw new IllegalArgumentException("SELF_RESTRICTION_FORBIDDEN");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("REASON_REQUIRED");
        }
        if (scope == RestrictionScope.TEMPORARY_RESTRICTION && (endsAtOrNull == null || !endsAtOrNull.isAfter(startsAt))) {
            throw new IllegalArgumentException("TEMPORARY_RESTRICTION_REQUIRES_END_TIME");
        }
        if (scope == RestrictionScope.PERMANENT_BAN && endsAtOrNull != null) {
            throw new IllegalArgumentException("PERMANENT_BAN_CANNOT_EXPIRE");
        }
    }

    public static boolean blocksCallingAndMatching(RestrictionScope scope) {
        return scope != RestrictionScope.WARNING;
    }

    public static boolean suspendsAccount(RestrictionScope scope) {
        return scope == RestrictionScope.ACCOUNT_SUSPENSION || scope == RestrictionScope.PERMANENT_BAN;
    }

    public static RestrictionStatus effectiveStatus(RestrictionStatus stored, Instant endsAt, Instant at) {
        if (stored == RestrictionStatus.ACTIVE && endsAt != null && !endsAt.isAfter(at)) {
            return RestrictionStatus.EXPIRED;
        }
        return stored;
    }

    public static boolean isEffectiveCallingBlock(
            RestrictionScope scope,
            RestrictionStatus status,
            Instant startsAt,
            Instant endsAt,
            Instant at) {
        return blocksCallingAndMatching(scope)
                && effectiveStatus(status, endsAt, at) == RestrictionStatus.ACTIVE
                && !startsAt.isAfter(at);
    }
}
