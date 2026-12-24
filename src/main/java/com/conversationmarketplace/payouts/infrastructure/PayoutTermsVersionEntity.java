package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_terms_versions", schema = "platform")
public class PayoutTermsVersionEntity {
    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String version;

    @Column(name = "threshold_paise", nullable = false)
    private long thresholdPaise;

    @Column(nullable = false, length = 32)
    private String frequency;

    @Column(name = "deduction_policy_ref", nullable = false, length = 160)
    private String deductionPolicyRef;

    @Column(name = "cutoff_policy_ref", nullable = false, length = 160)
    private String cutoffPolicyRef;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PayoutTermsVersionEntity() {
    }

    public PayoutTermsVersionEntity(
            UUID id,
            String version,
            long thresholdPaise,
            String frequency,
            String deductionPolicyRef,
            String cutoffPolicyRef,
            Instant effectiveAt,
            UUID createdBy,
            Instant createdAt) {
        this.id = id;
        this.version = version;
        this.thresholdPaise = thresholdPaise;
        this.frequency = frequency;
        this.deductionPolicyRef = deductionPolicyRef;
        this.cutoffPolicyRef = cutoffPolicyRef;
        this.effectiveAt = effectiveAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getVersion() { return version; }
    public long getThresholdPaise() { return thresholdPaise; }
    public String getFrequency() { return frequency; }
    public String getDeductionPolicyRef() { return deductionPolicyRef; }
    public String getCutoffPolicyRef() { return cutoffPolicyRef; }
    public Instant getEffectiveAt() { return effectiveAt; }
    public Instant getCreatedAt() { return createdAt; }
}
