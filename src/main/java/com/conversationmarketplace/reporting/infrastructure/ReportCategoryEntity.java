package com.conversationmarketplace.reporting.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "report_categories", schema = "platform")
public class ReportCategoryEntity {
    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 120)
    private String label;

    @Column(name = "default_severity", nullable = false, length = 16)
    private String defaultSeverity;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReportCategoryEntity() {
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
    public String getDefaultSeverity() { return defaultSeverity; }
    public boolean isActive() { return active; }
}
