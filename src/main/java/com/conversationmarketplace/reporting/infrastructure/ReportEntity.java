package com.conversationmarketplace.reporting.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reports", schema = "platform")
public class ReportEntity {
    public static final String STATUS_OPEN = "OPEN";

    @Id
    private UUID id;

    @Column(name = "reporter_id", nullable = false)
    private UUID reporterId;

    @Column(name = "subject_user_id", nullable = false)
    private UUID subjectUserId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false, length = 16)
    private String severity;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ReportEntity() {
    }

    public ReportEntity(
            UUID id, UUID reporterId, UUID subjectUserId, UUID sessionId,
            UUID categoryId, String severity, String description, Instant now) {
        this.id = id;
        this.reporterId = reporterId;
        this.subjectUserId = subjectUserId;
        this.sessionId = sessionId;
        this.categoryId = categoryId;
        this.severity = severity;
        this.description = description;
        this.status = STATUS_OPEN;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getReporterId() { return reporterId; }
    public UUID getSubjectUserId() { return subjectUserId; }
    public UUID getSessionId() { return sessionId; }
    public UUID getCategoryId() { return categoryId; }
    public String getSeverity() { return severity; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
