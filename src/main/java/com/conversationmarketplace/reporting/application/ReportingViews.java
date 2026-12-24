package com.conversationmarketplace.reporting.application;

import java.time.Instant;
import java.util.UUID;

public final class ReportingViews {
    private ReportingViews() {
    }

    public record ReportCategoryView(UUID id, String code, String label, String defaultSeverity) {
    }

    public record ReportView(
            UUID id,
            UUID subjectUserId,
            UUID sessionId,
            UUID categoryId,
            String severity,
            String description,
            String status,
            Instant createdAt
    ) {
    }

    public record BlockView(
            UUID id,
            UUID blockedUserId,
            boolean active,
            Instant updatedAt
    ) {
    }
}
