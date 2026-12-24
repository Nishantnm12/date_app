package com.conversationmarketplace.identity.infrastructure;

import com.conversationmarketplace.identity.contracts.OtpPurpose;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "otp_challenges", schema = "platform")
public class OtpChallengeEntity {
    @Id
    private UUID id;

    @Column(name = "phone_lookup_digest", nullable = false, length = 128)
    private String phoneLookupDigest;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 32)
    private OtpPurpose purpose;

    @Column(name = "challenge_digest", nullable = false, length = 128)
    private String challengeDigest;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected OtpChallengeEntity() {
    }

    public OtpChallengeEntity(
            UUID id,
            String phoneLookupDigest,
            OtpPurpose purpose,
            String challengeDigest,
            Instant expiresAt,
            int maxAttempts,
            Instant createdAt) {
        this.id = id;
        this.phoneLookupDigest = phoneLookupDigest;
        this.purpose = purpose;
        this.challengeDigest = challengeDigest;
        this.expiresAt = expiresAt;
        this.maxAttempts = maxAttempts;
        this.attempts = 0;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getPhoneLookupDigest() { return phoneLookupDigest; }
    public OtpPurpose getPurpose() { return purpose; }
    public String getChallengeDigest() { return challengeDigest; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public void incrementAttempts() { this.attempts += 1; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
}
