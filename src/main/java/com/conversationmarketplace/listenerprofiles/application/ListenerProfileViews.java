package com.conversationmarketplace.listenerprofiles.application;

import java.time.Instant;
import java.util.UUID;

public final class ListenerProfileViews {
    private ListenerProfileViews() {
    }

    public record VoiceUploadAuthView(
            UUID applicationId,
            String objectKey,
            String uploadUrl,
            Instant expiresAt,
            long maxBytes,
            int maxDurationSeconds
    ) {
    }

    public record VoiceAssetView(
            UUID id,
            UUID applicationId,
            String objectKey,
            String mime,
            long bytes,
            int durationSeconds,
            String scanStatus,
            String reviewStatus,
            String moderationReason,
            Instant updatedAt
    ) {
    }

    public record RateConfigurationView(
            UUID id,
            UUID listenerId,
            String policyVersion,
            Instant effectiveFrom,
            Instant effectiveTo,
            long paisePerUnit,
            int unitMs,
            String currency,
            String reason
    ) {
    }
}
