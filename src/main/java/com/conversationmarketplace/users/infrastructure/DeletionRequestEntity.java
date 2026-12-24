package com.conversationmarketplace.users.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deletion_requests", schema = "platform")
public class DeletionRequestEntity {
    public static final String STATUS_PENDING_VERIFICATION = "PENDING_VERIFICATION";
    public static final String STATUS_SCHEDULED = "SCHEDULED";
    public static final String STATUS_HELD = "HELD";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String SOURCE_IN_APP = "IN_APP";
    public static final String SOURCE_PUBLIC_WEB = "PUBLIC_WEB";

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "source", nullable = false, length = 32)
    private String source;

    @Column(name = "opaque_token_digest", unique = true, length = 128)
    private String opaqueTokenDigest;

    @Column(name = "legal_hold_reason", length = 255)
    private String legalHoldReason;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "scheduled_erasure_at")
    private Instant scheduledErasureAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected DeletionRequestEntity() {
    }

    public DeletionRequestEntity(
            UUID id,
            UUID userId,
            String status,
            String source,
            String opaqueTokenDigest,
            Instant requestedAt,
            Instant verifiedAt,
            Instant scheduledErasureAt) {
        this.id = id;
        this.userId = userId;
        this.status = status;
        this.source = source;
        this.opaqueTokenDigest = opaqueTokenDigest;
        this.requestedAt = requestedAt;
        this.verifiedAt = verifiedAt;
        this.scheduledErasureAt = scheduledErasureAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSource() { return source; }
    public String getOpaqueTokenDigest() { return opaqueTokenDigest; }
    public String getLegalHoldReason() { return legalHoldReason; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Instant getScheduledErasureAt() { return scheduledErasureAt; }
    public void setScheduledErasureAt(Instant scheduledErasureAt) { this.scheduledErasureAt = scheduledErasureAt; }
    public Instant getCompletedAt() { return completedAt; }
}
