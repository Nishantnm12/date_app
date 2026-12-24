package com.conversationmarketplace.reporting.domain;

import java.util.UUID;

/** Pure domain rules for bilateral blocks and safety reports. */
public final class ReportingRules {
    private ReportingRules() {
    }

    public static void validateDistinctParticipants(UUID actorId, UUID targetId, String errorCode) {
        if (actorId.equals(targetId)) {
            throw new IllegalArgumentException(errorCode);
        }
    }

    public static String validateDescription(String rawDescription) {
        if (rawDescription == null || rawDescription.isBlank()) {
            throw new IllegalArgumentException("REPORT_DESCRIPTION_REQUIRED");
        }
        String trimmed = rawDescription.trim();
        if (trimmed.length() < 10 || trimmed.length() > 2000) {
            throw new IllegalArgumentException("REPORT_DESCRIPTION_LENGTH_INVALID");
        }
        return trimmed;
    }
}
