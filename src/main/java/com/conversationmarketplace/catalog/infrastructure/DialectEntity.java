package com.conversationmarketplace.catalog.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dialects", schema = "platform")
public class DialectEntity {
    @Id
    private UUID id;
    @Column(name = "language_id", nullable = false)
    private UUID languageId;
    @Column(nullable = false, length = 64)
    private String code;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DialectEntity() {
    }

    public UUID getId() { return id; }
    public UUID getLanguageId() { return languageId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
}
