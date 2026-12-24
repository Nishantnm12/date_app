package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billable_intervals", schema = "platform")
public class BillableIntervalEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "start_evidence_id", nullable = false)
    private UUID startEvidenceId;

    @Column(name = "end_evidence_id")
    private UUID endEvidenceId;

    @Column(nullable = false)
    private int revision;

    protected BillableIntervalEntity() {
    }

    public BillableIntervalEntity(UUID id, UUID sessionId, Instant startAt, UUID startEvidenceId) {
        this.id = id;
        this.sessionId = sessionId;
        this.startAt = startAt;
        this.startEvidenceId = startEvidenceId;
        this.revision = 1;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }
    public UUID getEndEvidenceId() { return endEvidenceId; }
    public void setEndEvidenceId(UUID endEvidenceId) { this.endEvidenceId = endEvidenceId; }
}
