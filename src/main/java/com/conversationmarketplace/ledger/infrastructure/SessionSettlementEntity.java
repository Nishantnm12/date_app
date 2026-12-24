package com.conversationmarketplace.ledger.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_settlements", schema = "platform")
public class SessionSettlementEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(name = "journal_id", unique = true)
    private UUID journalId;

    @Column(name = "billable_ms", nullable = false)
    private long billableMs;

    @Column(name = "charge_paise", nullable = false)
    private long chargePaise;

    @Column(name = "calculation_version", nullable = false, length = 32)
    private String calculationVersion;

    @Column(name = "evidence_digest", nullable = false, length = 128)
    private String evidenceDigest;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SessionSettlementEntity() {
    }

    public SessionSettlementEntity(
            UUID id, UUID sessionId, UUID journalId, long billableMs,
            long chargePaise, String calculationVersion, String evidenceDigest, Instant createdAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.journalId = journalId;
        this.billableMs = billableMs;
        this.chargePaise = chargePaise;
        this.calculationVersion = calculationVersion;
        this.evidenceDigest = evidenceDigest;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public UUID getJournalId() { return journalId; }
    public long getBillableMs() { return billableMs; }
    public long getChargePaise() { return chargePaise; }
    public String getCalculationVersion() { return calculationVersion; }
    public String getEvidenceDigest() { return evidenceDigest; }
    public Instant getCreatedAt() { return createdAt; }
}
