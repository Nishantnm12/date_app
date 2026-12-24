package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rate_snapshots", schema = "platform")
public class RateSnapshotEntity {
    @Id
    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "rate_version", nullable = false, length = 32)
    private String rateVersion;

    @Column(name = "billing_policy_version", nullable = false, length = 32)
    private String billingPolicyVersion;

    @Column(name = "unit_ms", nullable = false)
    private int unitMs;

    @Column(name = "paise_per_unit", nullable = false)
    private long paisePerUnit;

    @Column(name = "split_policy_version", nullable = false, length = 32)
    private String splitPolicyVersion;

    @Column(name = "authorized_limit_paise", nullable = false)
    private long authorizedLimitPaise;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RateSnapshotEntity() {
    }

    public RateSnapshotEntity(
            UUID sessionId, String rateVersion, String billingPolicyVersion,
            int unitMs, long paisePerUnit, String splitPolicyVersion,
            long authorizedLimitPaise, String currency, Instant createdAt) {
        this.sessionId = sessionId;
        this.rateVersion = rateVersion;
        this.billingPolicyVersion = billingPolicyVersion;
        this.unitMs = unitMs;
        this.paisePerUnit = paisePerUnit;
        this.splitPolicyVersion = splitPolicyVersion;
        this.authorizedLimitPaise = authorizedLimitPaise;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public UUID getSessionId() { return sessionId; }
    public String getRateVersion() { return rateVersion; }
    public String getBillingPolicyVersion() { return billingPolicyVersion; }
    public int getUnitMs() { return unitMs; }
    public long getPaisePerUnit() { return paisePerUnit; }
    public String getSplitPolicyVersion() { return splitPolicyVersion; }
    public long getAuthorizedLimitPaise() { return authorizedLimitPaise; }
    public String getCurrency() { return currency; }
}
