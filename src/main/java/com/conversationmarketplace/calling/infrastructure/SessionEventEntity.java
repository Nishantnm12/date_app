package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_events", schema = "platform")
public class SessionEventEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(nullable = false)
    private int sequence;

    @Column(name = "from_state", length = 32)
    private String fromState;

    @Column(name = "to_state", nullable = false, length = 32)
    private String toState;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(name = "event_key", nullable = false, length = 160)
    private String eventKey;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected SessionEventEntity() {
    }

    public SessionEventEntity(
            UUID id, UUID sessionId, int sequence, String fromState, String toState,
            UUID actorId, String source, String eventKey, Instant occurredAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.sequence = sequence;
        this.fromState = fromState;
        this.toState = toState;
        this.actorId = actorId;
        this.source = source;
        this.eventKey = eventKey;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public int getSequence() { return sequence; }
    public String getToState() { return toState; }
}
