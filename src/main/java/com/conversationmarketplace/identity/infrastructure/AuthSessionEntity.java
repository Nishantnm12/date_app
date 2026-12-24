package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auth_sessions", schema = "platform")
public class AuthSessionEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "device_ref", nullable = false, length = 128)
    private String deviceRef;

    @Column(name = "auth_epoch", nullable = false)
    private long authEpoch;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected AuthSessionEntity() {
    }

    public AuthSessionEntity(UUID id, UUID userId, String deviceRef, long authEpoch, Instant now) {
        this.id = id;
        this.userId = userId;
        this.deviceRef = deviceRef;
        this.authEpoch = authEpoch;
        this.createdAt = now;
        this.lastSeenAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getDeviceRef() { return deviceRef; }
    public long getAuthEpoch() { return authEpoch; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }
    public boolean isRevoked() { return revokedAt != null; }
}
