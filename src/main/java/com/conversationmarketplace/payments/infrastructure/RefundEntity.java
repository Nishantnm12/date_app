package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refunds", schema = "platform")
public class RefundEntity {
    public static final String STATE_PENDING = "PENDING";
    public static final String STATE_SUCCEEDED = "SUCCEEDED";
    public static final String STATE_FAILED = "FAILED";
    public static final String STATE_UNKNOWN = "UNKNOWN";

    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "review_id")
    private UUID reviewId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "provider_refund_ref", unique = true, length = 160)
    private String providerRefundRef;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(nullable = false, length = 32)
    private String state;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 160)
    private String idempotencyKey;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Column(name = "executed_by")
    private UUID executedBy;

    @Column(name = "journal_id", unique = true)
    private UUID journalId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected RefundEntity() {
    }

    public RefundEntity(
            UUID id,
            UUID paymentId,
            UUID reviewId,
            String provider,
            long amountPaise,
            String currency,
            String reason,
            String idempotencyKey,
            String requestDigest,
            UUID executedBy,
            Instant now) {
        this.id = id;
        this.paymentId = paymentId;
        this.reviewId = reviewId;
        this.provider = provider;
        this.amountPaise = amountPaise;
        this.currency = currency;
        this.state = STATE_PENDING;
        this.reason = reason;
        this.idempotencyKey = idempotencyKey;
        this.requestDigest = requestDigest;
        this.executedBy = executedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getReviewId() { return reviewId; }
    public String getProvider() { return provider; }
    public String getProviderRefundRef() { return providerRefundRef; }
    public void setProviderRefundRef(String providerRefundRef) { this.providerRefundRef = providerRefundRef; }
    public long getAmountPaise() { return amountPaise; }
    public String getCurrency() { return currency; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getReason() { return reason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestDigest() { return requestDigest; }
    public UUID getExecutedBy() { return executedBy; }
    public UUID getJournalId() { return journalId; }
    public void setJournalId(UUID journalId) { this.journalId = journalId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
