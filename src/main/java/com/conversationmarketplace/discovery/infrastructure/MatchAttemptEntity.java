package com.conversationmarketplace.discovery.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "match_attempts", schema = "platform")
public class MatchAttemptEntity {
    public static final String STATUS_MATCHED = "MATCHED";
    public static final String STATUS_UNAVAILABLE = "UNAVAILABLE";

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "matched_listener_id")
    private UUID matchedListenerId;

    @Column(name = "reserved_session_id")
    private UUID reservedSessionId;

    @Column(name = "rate_paise_per_unit")
    private Long ratePaisePerUnit;

    @Column(name = "rate_unit_ms")
    private Integer rateUnitMs;

    @Column(name = "rate_policy_version", length = 32)
    private String ratePolicyVersion;

    @Column(name = "ranking_version", nullable = false, length = 32)
    private String rankingVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchAttemptEntity() {
    }

    public MatchAttemptEntity(
            UUID id, UUID customerId, String idempotencyKey, String requestDigest,
            String status, UUID matchedListenerId, UUID reservedSessionId,
            Long ratePaisePerUnit, Integer rateUnitMs, String ratePolicyVersion,
            String rankingVersion, Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.requestDigest = requestDigest;
        this.status = status;
        this.matchedListenerId = matchedListenerId;
        this.reservedSessionId = reservedSessionId;
        this.ratePaisePerUnit = ratePaisePerUnit;
        this.rateUnitMs = rateUnitMs;
        this.ratePolicyVersion = ratePolicyVersion;
        this.rankingVersion = rankingVersion;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestDigest() { return requestDigest; }
    public String getStatus() { return status; }
    public UUID getMatchedListenerId() { return matchedListenerId; }
    public UUID getReservedSessionId() { return reservedSessionId; }
    public Long getRatePaisePerUnit() { return ratePaisePerUnit; }
    public Integer getRateUnitMs() { return rateUnitMs; }
    public String getRatePolicyVersion() { return ratePolicyVersion; }
    public String getRankingVersion() { return rankingVersion; }
    public Instant getCreatedAt() { return createdAt; }
}
