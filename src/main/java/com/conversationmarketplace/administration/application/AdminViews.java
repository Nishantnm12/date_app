package com.conversationmarketplace.administration.application;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class AdminViews {
    private AdminViews() {
    }

    public record RoleView(
            UUID id,
            String code,
            String description,
            boolean staffRole,
            Set<String> permissions
    ) {
    }

    public record PermissionView(
            UUID id,
            String code,
            String description
    ) {
    }

    public record UserRoleAssignmentView(
            UUID id,
            UUID userId,
            String roleCode,
            UUID grantedBy,
            String reason,
            Instant createdAt
    ) {
    }
}
