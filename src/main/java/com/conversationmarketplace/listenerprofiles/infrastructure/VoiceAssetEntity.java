package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "voice_assets", schema = "platform")
public class VoiceAssetEntity {
    public static final String SCAN_PENDING_UPLOAD = "PENDING_UPLOAD";
    public static final String SCAN_QUARANTINED = "QUARANTINED";
    public static final String SCAN_CLEAN = "CLEAN";
    public static final String SCAN_REJECTED = "REJECTED";

    public static final String REVIEW_PENDING = "PENDING";
    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "object_key", nullable = false, unique = true, length = 255)
    private String objectKey;

    @Column(nullable = false, length = 64)
    private String mime;

    @Column(nullable = false)
    private long bytes;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(nullable = false, length = 128)
    private String checksum;

    @Column(name = "scan_status", nullable = false, length = 32)
    private String scanStatus;

    @Column(name = "review_status", nullable = false, length = 32)
    private String reviewStatus;

    @Column(name = "moderation_reason", length = 255)
    private String moderationReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected VoiceAssetEntity() {
    }

    public VoiceAssetEntity(
            UUID id,
            UUID userId,
            UUID applicationId,
            String objectKey,
            String mime,
            long bytes,
            int durationSeconds,
            String checksum,
            String scanStatus,
            Instant now) {
        this.id = id;
        this.userId = userId;
        this.applicationId = applicationId;
        this.objectKey = objectKey;
        this.mime = mime;
        this.bytes = bytes;
        this.durationSeconds = durationSeconds;
        this.checksum = checksum;
        this.scanStatus = scanStatus;
        this.reviewStatus = REVIEW_PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getApplicationId() { return applicationId; }
    public String getObjectKey() { return objectKey; }
    public String getMime() { return mime; }
    public long getBytes() { return bytes; }
    public int getDurationSeconds() { return durationSeconds; }
    public String getChecksum() { return checksum; }
    public String getScanStatus() { return scanStatus; }
    public void setScanStatus(String scanStatus) { this.scanStatus = scanStatus; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getModerationReason() { return moderationReason; }
    public void setModerationReason(String moderationReason) { this.moderationReason = moderationReason; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
