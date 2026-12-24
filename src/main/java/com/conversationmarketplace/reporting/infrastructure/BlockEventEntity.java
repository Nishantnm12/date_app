package com.conversationmarketplace.reporting.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "block_events", schema = "platform")
public class BlockEventEntity {
    public static final String ACTION_BLOCKED = "BLOCKED";
    public static final String ACTION_UNBLOCKED = "UNBLOCKED";

    @Id
    private UUID id;

    @Column(name = "block_id", nullable = false)
    private UUID blockId;

    @Column(nullable = false, length = 16)
    private String action;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(length = 255)
    private String reason;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected BlockEventEntity() {
    }

    public BlockEventEntity(UUID id, UUID blockId, String action, UUID actorId, String reason, Instant occurredAt) {
        this.id = id;
        this.blockId = blockId;
        this.action = action;
        this.actorId = actorId;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getBlockId() { return blockId; }
    public String getAction() { return action; }
    public Instant getOccurredAt() { return occurredAt; }
}
