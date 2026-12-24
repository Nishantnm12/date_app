package com.conversationmarketplace.earnings.infrastructure;

import com.conversationmarketplace.earnings.contracts.EarningState;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "earning_lifecycle_events", schema = "platform")
public class EarningLifecycleEventEntity {
    @Id
    private UUID id;

    @Column(name = "earning_id", nullable = false)
    private UUID earningId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private EarningState state;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "source_ref", nullable = false, length = 160)
    private String sourceRef;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected EarningLifecycleEventEntity() {
    }

    public EarningLifecycleEventEntity(
            UUID id, UUID earningId, EarningState state, long amountPaise, String sourceRef, Instant occurredAt) {
        this.id = id;
        this.earningId = earningId;
        this.state = state;
        this.amountPaise = amountPaise;
        this.sourceRef = sourceRef;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getEarningId() { return earningId; }
    public EarningState getState() { return state; }
    public long getAmountPaise() { return amountPaise; }
    public String getSourceRef() { return sourceRef; }
    public Instant getOccurredAt() { return occurredAt; }
}
