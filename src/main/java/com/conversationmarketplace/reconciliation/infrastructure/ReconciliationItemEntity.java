package com.conversationmarketplace.reconciliation.infrastructure;

import com.conversationmarketplace.reconciliation.domain.ReconciliationRules;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_items", schema = "platform")
public class ReconciliationItemEntity {
    @Id
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 32)
    private ReconciliationRules.ItemType itemType;

    @Column(name = "provider_ref", length = 160)
    private String providerRef;

    @Column(name = "internal_ref_id")
    private UUID internalRefId;

    @Column(name = "expected_paise", nullable = false)
    private long expectedPaise;

    @Column(name = "observed_paise", nullable = false)
    private long observedPaise;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ReconciliationRules.ItemStatus status;

    @Column(name = "resolution_action", length = 64)
    private String resolutionAction;

    @Column(name = "resolution_reason", length = 255)
    private String resolutionReason;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ReconciliationItemEntity() {
    }

    public ReconciliationItemEntity(
            UUID id,
            UUID runId,
            ReconciliationRules.ItemType itemType,
            String providerRef,
            UUID internalRefId,
            long expectedPaise,
            long observedPaise,
            ReconciliationRules.ItemStatus status,
            Instant createdAt) {
        this.id = id;
        this.runId = runId;
        this.itemType = itemType;
        this.providerRef = providerRef;
        this.internalRefId = internalRefId;
        this.expectedPaise = expectedPaise;
        this.observedPaise = observedPaise;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getRunId() { return runId; }
    public ReconciliationRules.ItemType getItemType() { return itemType; }
    public String getProviderRef() { return providerRef; }
    public UUID getInternalRefId() { return internalRefId; }
    public long getExpectedPaise() { return expectedPaise; }
    public long getObservedPaise() { return observedPaise; }
    public ReconciliationRules.ItemStatus getStatus() { return status; }
    public void setStatus(ReconciliationRules.ItemStatus status) { this.status = status; }
    public String getResolutionAction() { return resolutionAction; }
    public void setResolutionAction(String resolutionAction) { this.resolutionAction = resolutionAction; }
    public String getResolutionReason() { return resolutionReason; }
    public void setResolutionReason(String resolutionReason) { this.resolutionReason = resolutionReason; }
    public UUID getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(UUID resolvedBy) { this.resolvedBy = resolvedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
