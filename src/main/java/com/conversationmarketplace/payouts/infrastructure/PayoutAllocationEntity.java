package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_allocations", schema = "platform")
public class PayoutAllocationEntity {
    public static final String STATE_RESERVED = "RESERVED";
    public static final String STATE_PAID = "PAID";
    public static final String STATE_RELEASED = "RELEASED";

    @Id
    private UUID id;

    @Column(name = "payout_id", nullable = false)
    private UUID payoutId;

    @Column(name = "earning_id", nullable = false)
    private UUID earningId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 32)
    private String state;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PayoutAllocationEntity() {
    }

    public PayoutAllocationEntity(UUID id, UUID payoutId, UUID earningId, long amountPaise, Instant now) {
        this.id = id;
        this.payoutId = payoutId;
        this.earningId = earningId;
        this.amountPaise = amountPaise;
        this.state = STATE_RESERVED;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getPayoutId() { return payoutId; }
    public UUID getEarningId() { return earningId; }
    public long getAmountPaise() { return amountPaise; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
