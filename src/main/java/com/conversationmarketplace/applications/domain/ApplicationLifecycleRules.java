package com.conversationmarketplace.applications.domain;

import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;

import java.util.UUID;

/** Pure domain rules for listener application prerequisites and state transitions. */
public final class ApplicationLifecycleRules {
    private ApplicationLifecycleRules() {
    }

    public static void validateDeclaredAge(int declaredAge) {
        if (declaredAge < 18) {
            throw new IllegalArgumentException("ADULT_ELIGIBILITY_REQUIRED");
        }
    }

    public static boolean canEdit(ListenerApplicationStatus status) {
        return status == ListenerApplicationStatus.DRAFT;
    }

    public static boolean canSubmit(ListenerApplicationStatus status) {
        return status == ListenerApplicationStatus.DRAFT;
    }

    public static boolean canDecide(ListenerApplicationStatus status) {
        return status == ListenerApplicationStatus.SUBMITTED || status == ListenerApplicationStatus.UNDER_REVIEW;
    }

    public static void validateReviewerDecision(UUID reviewerId, UUID applicantId, String reason) {
        if (reviewerId.equals(applicantId)) {
            throw new IllegalArgumentException("SELF_APPROVAL_FORBIDDEN");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("REASON_REQUIRED");
        }
    }
}
