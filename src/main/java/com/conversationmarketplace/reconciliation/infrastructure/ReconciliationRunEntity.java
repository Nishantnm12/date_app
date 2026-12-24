package com.conversationmarketplace.reconciliation.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_runs", schema = "platform")
public class ReconciliationRunEntity {
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_DISCREPANCIES_FOUND = "DISCREPANCIES_FOUND";

    @Id
    private UUID id;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "period_start", nullable = false)
    private Instant periodStart;

    @Column(name = "period_end", nullable = false)
    private Instant periodEnd;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "total_items", nullable = false)
    private int totalItems;

    @Column(name = "discrepancy_count", nullable = false)
    private int discrepancyCount;

    @Column(name = "initiated_by")
    private UUID initiatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ReconciliationRunEntity() {
    }

    public ReconciliationRunEntity(
            UUID id,
            String provider,
            Instant periodStart,
            Instant periodEnd,
            String status,
            int totalItems,
            int discrepancyCount,
            UUID initiatedBy,
            Instant now) {
        this.id = id;
        this.provider = provider;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.status = status;
        this.totalItems = totalItems;
        this.discrepancyCount = discrepancyCount;
        this.initiatedBy = initiatedBy;
        this.createdAt = now;
        this.completedAt = now;
    }

    public UUID getId() { return id; }
    public String getProvider() { return provider; }
    public Instant getPeriodStart() { return periodStart; }
    public Instant getPeriodEnd() { return periodEnd; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getTotalItems() { return totalItems; }
    public int getDiscrepancyCount() { return discrepancyCount; }
    public void setDiscrepancyCount(int discrepancyCount) { this.discrepancyCount = discrepancyCount; }
    public UUID getInitiatedBy() { return initiatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
}
