package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "training_modules", schema = "platform")
public class TrainingModuleEntity {
    @Id
    private UUID id;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false, length = 32)
    private String version;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "content_markdown", nullable = false)
    private String contentMarkdown;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TrainingModuleEntity() {
    }

    public TrainingModuleEntity(UUID id, String code, String version, String title, String contentMarkdown, boolean active, Instant createdAt) {
        this.id = id;
        this.code = code;
        this.version = version;
        this.title = title;
        this.contentMarkdown = contentMarkdown;
        this.active = active;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getVersion() { return version; }
    public String getTitle() { return title; }
    public String getContentMarkdown() { return contentMarkdown; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
