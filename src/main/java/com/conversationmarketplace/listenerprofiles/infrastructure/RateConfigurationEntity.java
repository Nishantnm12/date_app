package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rate_configurations", schema = "platform")
public class RateConfigurationEntity {
    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "policy_version", nullable = false, length = 32)
    private String policyVersion;

    @Column(name = "effective_from", nullable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_to")
    private Instant effectiveTo;

    @Column(name = "paise_per_unit", nullable = false)
    private long paisePerUnit;

    @Column(name = "unit_ms", nullable = false)
    private int unitMs;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RateConfigurationEntity() {
    }

    public RateConfigurationEntity(
            UUID id,
            UUID listenerId,
            String policyVersion,
            Instant effectiveFrom,
            Instant effectiveTo,
            long paisePerUnit,
            int unitMs,
            String currency,
            UUID createdBy,
            String reason,
            Instant createdAt) {
        this.id = id;
        this.listenerId = listenerId;
        this.policyVersion = policyVersion;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.paisePerUnit = paisePerUnit;
        this.unitMs = unitMs;
        this.currency = currency;
        this.createdBy = createdBy;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public String getPolicyVersion() { return policyVersion; }
    public Instant getEffectiveFrom() { return effectiveFrom; }
    public Instant getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(Instant effectiveTo) { this.effectiveTo = effectiveTo; }
    public long getPaisePerUnit() { return paisePerUnit; }
    public int getUnitMs() { return unitMs; }
    public String getCurrency() { return currency; }
    public UUID getCreatedBy() { return createdBy; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
