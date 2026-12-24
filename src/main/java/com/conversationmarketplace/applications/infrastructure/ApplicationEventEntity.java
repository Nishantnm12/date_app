package com.conversationmarketplace.applications.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "application_events", schema = "platform")
public class ApplicationEventEntity {
    @Id
    private UUID id;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "from_state", length = 32)
    private String fromState;

    @Column(name = "to_state", nullable = false, length = 32)
    private String toState;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected ApplicationEventEntity() {
    }

    public ApplicationEventEntity(
            UUID id, UUID applicationId, String fromState, String toState, UUID actorId, String reason, Instant occurredAt) {
        this.id = id;
        this.applicationId = applicationId;
        this.fromState = fromState;
        this.toState = toState;
        this.actorId = actorId;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getApplicationId() { return applicationId; }
    public String getFromState() { return fromState; }
    public String getToState() { return toState; }
    public UUID getActorId() { return actorId; }
    public String getReason() { return reason; }
    public Instant getOccurredAt() { return occurredAt; }
}
