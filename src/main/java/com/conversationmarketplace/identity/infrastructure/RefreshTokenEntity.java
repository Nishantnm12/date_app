package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens", schema = "platform")
public class RefreshTokenEntity {
    @Id
    private UUID id;

    @Column(name = "auth_session_id", nullable = false)
    private UUID authSessionId;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(name = "token_digest", nullable = false, unique = true, length = 128)
    private String tokenDigest;

    @Column(name = "parent_id", unique = true)
    private UUID parentId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected RefreshTokenEntity() {
    }

    public RefreshTokenEntity(
            UUID id,
            UUID authSessionId,
            UUID familyId,
            String tokenDigest,
            UUID parentId,
            Instant expiresAt,
            Instant createdAt) {
        this.id = id;
        this.authSessionId = authSessionId;
        this.familyId = familyId;
        this.tokenDigest = tokenDigest;
        this.parentId = parentId;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getAuthSessionId() { return authSessionId; }
    public UUID getFamilyId() { return familyId; }
    public String getTokenDigest() { return tokenDigest; }
    public UUID getParentId() { return parentId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
}
