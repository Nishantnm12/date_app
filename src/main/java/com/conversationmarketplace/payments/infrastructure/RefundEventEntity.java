package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refund_events", schema = "platform")
public class RefundEventEntity {
    @Id
    private UUID id;

    @Column(name = "refund_id", nullable = false)
    private UUID refundId;

    @Column(name = "from_state", length = 32)
    private String fromState;

    @Column(name = "to_state", nullable = false, length = 32)
    private String toState;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "source_ref", length = 160)
    private String sourceRef;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected RefundEventEntity() {
    }

    public RefundEventEntity(
            UUID id,
            UUID refundId,
            String fromState,
            String toState,
            String eventType,
            String sourceRef,
            UUID actorId,
            Instant occurredAt) {
        this.id = id;
        this.refundId = refundId;
        this.fromState = fromState;
        this.toState = toState;
        this.eventType = eventType;
        this.sourceRef = sourceRef;
        this.actorId = actorId;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getRefundId() { return refundId; }
    public String getFromState() { return fromState; }
    public String getToState() { return toState; }
    public String getEventType() { return eventType; }
    public String getSourceRef() { return sourceRef; }
    public UUID getActorId() { return actorId; }
    public Instant getOccurredAt() { return occurredAt; }
}
