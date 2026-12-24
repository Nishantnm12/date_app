package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "spending_fences", schema = "platform")
public class SpendingFenceEntity {
    @Id
    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "stop_at")
    private Instant stopAt;

    @Column(name = "maximum_charge_paise", nullable = false)
    private long maximumChargePaise;

    @Column(name = "policy_version", nullable = false, length = 32)
    private String policyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SpendingFenceEntity() {
    }

    public SpendingFenceEntity(UUID sessionId, long maximumChargePaise, String policyVersion, Instant createdAt) {
        this.sessionId = sessionId;
        this.maximumChargePaise = maximumChargePaise;
        this.policyVersion = policyVersion;
        this.createdAt = createdAt;
    }

    public UUID getSessionId() { return sessionId; }
    public Instant getStopAt() { return stopAt; }
    public void setStopAt(Instant stopAt) { this.stopAt = stopAt; }
    public long getMaximumChargePaise() { return maximumChargePaise; }
}
