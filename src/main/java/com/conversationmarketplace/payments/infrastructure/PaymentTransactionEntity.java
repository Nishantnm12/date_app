package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_transactions", schema = "platform")
public class PaymentTransactionEntity {
    public static final String STATE_INITIATED = "INITIATED";
    public static final String STATE_CAPTURED = "CAPTURED";
    public static final String STATE_FAILED = "FAILED";
    public static final String STATE_REFUNDED = "REFUNDED";

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "provider_payment_ref", unique = true, length = 160)
    private String providerPaymentRef;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(nullable = false, length = 32)
    private String state;

    @Column(name = "idempotency_key", nullable = false, length = 160)
    private String idempotencyKey;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected PaymentTransactionEntity() {
    }

    public PaymentTransactionEntity(
            UUID id, UUID userId, String provider, String providerPaymentRef,
            long amountPaise, String currency, String idempotencyKey,
            String requestDigest, Instant now) {
        this.id = id;
        this.userId = userId;
        this.provider = provider;
        this.providerPaymentRef = providerPaymentRef;
        this.amountPaise = amountPaise;
        this.currency = currency;
        this.state = STATE_INITIATED;
        this.idempotencyKey = idempotencyKey;
        this.requestDigest = requestDigest;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getProvider() { return provider; }
    public String getProviderPaymentRef() { return providerPaymentRef; }
    public long getAmountPaise() { return amountPaise; }
    public String getCurrency() { return currency; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestDigest() { return requestDigest; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
