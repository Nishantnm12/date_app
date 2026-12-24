package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "funding_reservations", schema = "platform")
public class FundingReservationEntity {
    public static final String STATE_RESERVED = "RESERVED";
    public static final String STATE_CONSUMED = "CONSUMED";
    public static final String STATE_RELEASED = "RELEASED";

    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "authorization_ref", nullable = false, length = 160)
    private String authorizationRef;

    @Column(name = "ceiling_paise", nullable = false)
    private long ceilingPaise;

    @Column(name = "consumed_paise", nullable = false)
    private long consumedPaise;

    @Column(name = "released_paise", nullable = false)
    private long releasedPaise;

    @Column(nullable = false, length = 32)
    private String state;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected FundingReservationEntity() {
    }

    public FundingReservationEntity(
            UUID id, UUID sessionId, UUID userId, String authorizationRef,
            long ceilingPaise, Instant expiresAt, Instant now) {
        this.id = id;
        this.sessionId = sessionId;
        this.userId = userId;
        this.authorizationRef = authorizationRef;
        this.ceilingPaise = ceilingPaise;
        this.consumedPaise = 0L;
        this.releasedPaise = 0L;
        this.state = STATE_RESERVED;
        this.expiresAt = expiresAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public UUID getUserId() { return userId; }
    public long getCeilingPaise() { return ceilingPaise; }
    public long getConsumedPaise() { return consumedPaise; }
    public void setConsumedPaise(long consumedPaise) { this.consumedPaise = consumedPaise; }
    public long getReleasedPaise() { return releasedPaise; }
    public void setReleasedPaise(long releasedPaise) { this.releasedPaise = releasedPaise; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
