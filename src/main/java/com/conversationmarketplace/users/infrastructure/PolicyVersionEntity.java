package com.conversationmarketplace.users.infrastructure;

import com.conversationmarketplace.users.contracts.PolicyKind;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "policy_versions", schema = "platform")
public class PolicyVersionEntity {
    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 32)
    private PolicyKind kind;

    @Column(name = "version", nullable = false, length = 32)
    private String version;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "content_digest", nullable = false, length = 128)
    private String contentDigest;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PolicyVersionEntity() {
    }

    public UUID getId() { return id; }
    public PolicyKind getKind() { return kind; }
    public String getVersion() { return version; }
    public String getTitle() { return title; }
    public String getContentDigest() { return contentDigest; }
    public Instant getEffectiveAt() { return effectiveAt; }
    public boolean isActive() { return active; }
}
