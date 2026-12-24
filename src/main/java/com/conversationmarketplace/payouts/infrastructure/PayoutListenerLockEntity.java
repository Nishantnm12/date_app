package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_listener_locks", schema = "platform")
public class PayoutListenerLockEntity {
    @Id
    @Column(name = "listener_id")
    private UUID listenerId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PayoutListenerLockEntity() {
    }

    public PayoutListenerLockEntity(UUID listenerId, Instant updatedAt) {
        this.listenerId = listenerId;
        this.updatedAt = updatedAt;
    }

    public UUID getListenerId() { return listenerId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
