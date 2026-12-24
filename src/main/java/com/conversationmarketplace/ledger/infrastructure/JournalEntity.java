package com.conversationmarketplace.ledger.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "journals", schema = "platform")
public class JournalEntity {
    @Id
    private UUID id;

    @Column(name = "business_type", nullable = false, length = 64)
    private String businessType;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 160)
    private String idempotencyKey;

    @Column(name = "reversal_of", unique = true)
    private UUID reversalOf;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JournalEntity() {
    }

    public JournalEntity(
            UUID id, String businessType, UUID businessId, String idempotencyKey,
            UUID reversalOf, Instant postedAt, String currency, String reason,
            String requestDigest, Instant createdAt) {
        this.id = id;
        this.businessType = businessType;
        this.businessId = businessId;
        this.idempotencyKey = idempotencyKey;
        this.reversalOf = reversalOf;
        this.postedAt = postedAt;
        this.currency = currency;
        this.reason = reason;
        this.requestDigest = requestDigest;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getBusinessType() { return businessType; }
    public UUID getBusinessId() { return businessId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public UUID getReversalOf() { return reversalOf; }
    public Instant getPostedAt() { return postedAt; }
    public String getCurrency() { return currency; }
    public String getReason() { return reason; }
    public String getRequestDigest() { return requestDigest; }
}
