package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mfa_challenges", schema = "platform")
public class MfaChallengeEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "auth_session_id", nullable = false)
    private UUID authSessionId;

    @Column(name = "challenge_digest", nullable = false, length = 128)
    private String challengeDigest;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MfaChallengeEntity() {
    }

    public MfaChallengeEntity(
            UUID id,
            UUID userId,
            UUID authSessionId,
            String challengeDigest,
            Instant expiresAt,
            Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.authSessionId = authSessionId;
        this.challengeDigest = challengeDigest;
        this.expiresAt = expiresAt;
        this.attempts = 0;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getAuthSessionId() { return authSessionId; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public void incrementAttempts() { this.attempts += 1; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
}
