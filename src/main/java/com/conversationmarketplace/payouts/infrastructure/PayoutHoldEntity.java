package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_holds", schema = "platform")
public class PayoutHoldEntity {
    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "case_id")
    private UUID caseId;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "rule_version", nullable = false, length = 32)
    private String ruleVersion;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "placed_by")
    private UUID placedBy;

    @Column(name = "released_by")
    private UUID releasedBy;

    @Column(name = "release_reason", length = 255)
    private String releaseReason;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected PayoutHoldEntity() {
    }

    public PayoutHoldEntity(
            UUID id,
            UUID listenerId,
            UUID caseId,
            String reason,
            String ruleVersion,
            UUID placedBy,
            Instant startsAt,
            Instant endsAt,
            Instant now) {
        this.id = id;
        this.listenerId = listenerId;
        this.caseId = caseId;
        this.reason = reason;
        this.ruleVersion = ruleVersion;
        this.active = true;
        this.placedBy = placedBy;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isEffective(Instant at) {
        return active && !startsAt.isAfter(at) && (endsAt == null || endsAt.isAfter(at));
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public UUID getCaseId() { return caseId; }
    public String getReason() { return reason; }
    public String getRuleVersion() { return ruleVersion; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public UUID getPlacedBy() { return placedBy; }
    public UUID getReleasedBy() { return releasedBy; }
    public void setReleasedBy(UUID releasedBy) { this.releasedBy = releasedBy; }
    public String getReleaseReason() { return releaseReason; }
    public void setReleaseReason(String releaseReason) { this.releaseReason = releaseReason; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
