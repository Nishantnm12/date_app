package com.conversationmarketplace.earnings.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "earning_allocations", schema = "platform")
public class EarningAllocationEntity {
    @Id
    @Column(name = "earning_id")
    private UUID earningId;

    @Column(name = "pending_paise", nullable = false)
    private long pendingPaise;

    @Column(name = "available_paise", nullable = false)
    private long availablePaise;

    @Column(name = "payout_requested_paise", nullable = false)
    private long payoutRequestedPaise;

    @Column(name = "paid_paise", nullable = false)
    private long paidPaise;

    @Column(name = "held_paise", nullable = false)
    private long heldPaise;

    @Column(name = "reversed_paise", nullable = false)
    private long reversedPaise;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected EarningAllocationEntity() {
    }

    public EarningAllocationEntity(UUID earningId, long pendingPaise, Instant updatedAt) {
        this.earningId = earningId;
        this.pendingPaise = pendingPaise;
        this.updatedAt = updatedAt;
    }

    public UUID getEarningId() { return earningId; }
    public long getPendingPaise() { return pendingPaise; }
    public long getAvailablePaise() { return availablePaise; }
    public long getPayoutRequestedPaise() { return payoutRequestedPaise; }
    public long getPaidPaise() { return paidPaise; }
    public long getHeldPaise() { return heldPaise; }
    public long getReversedPaise() { return reversedPaise; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setPendingPaise(long pendingPaise) { this.pendingPaise = pendingPaise; }
    public void setAvailablePaise(long availablePaise) { this.availablePaise = availablePaise; }
    public void setPayoutRequestedPaise(long payoutRequestedPaise) { this.payoutRequestedPaise = payoutRequestedPaise; }
    public void setPaidPaise(long paidPaise) { this.paidPaise = paidPaise; }
    public void setHeldPaise(long heldPaise) { this.heldPaise = heldPaise; }
    public void setReversedPaise(long reversedPaise) { this.reversedPaise = reversedPaise; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
