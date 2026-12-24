package com.conversationmarketplace.safety.infrastructure;

import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.RestrictionStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "restrictions", schema = "platform")
public class RestrictionEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private RestrictionScope scope;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "source_action_id")
    private UUID sourceActionId;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RestrictionStatus status;

    @Column(name = "lifted_by")
    private UUID liftedBy;

    @Column(name = "lifted_reason", length = 255)
    private String liftedReason;

    @Column(name = "lifted_at")
    private Instant liftedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected RestrictionEntity() {
    }

    public RestrictionEntity(
            UUID id, UUID userId, RestrictionScope scope, String reason,
            UUID actorId, Instant startsAt, Instant endsAt, Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.scope = scope;
        this.reason = reason;
        this.actorId = actorId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = RestrictionStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public RestrictionScope getScope() { return scope; }
    public String getReason() { return reason; }
    public UUID getActorId() { return actorId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public RestrictionStatus getStatus() { return status; }
    public void setStatus(RestrictionStatus status) { this.status = status; }
    public UUID getLiftedBy() { return liftedBy; }
    public void setLiftedBy(UUID liftedBy) { this.liftedBy = liftedBy; }
    public String getLiftedReason() { return liftedReason; }
    public void setLiftedReason(String liftedReason) { this.liftedReason = liftedReason; }
    public Instant getLiftedAt() { return liftedAt; }
    public void setLiftedAt(Instant liftedAt) { this.liftedAt = liftedAt; }
}
