package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_events", schema = "platform")
public class PaymentEventEntity {
    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "provider_event_id", nullable = false, length = 160)
    private String providerEventId;

    @Column(name = "payload_digest", nullable = false, length = 128)
    private String payloadDigest;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected PaymentEventEntity() {
    }

    public PaymentEventEntity(
            UUID id, UUID paymentId, String provider, String providerEventId,
            String payloadDigest, String eventType, Instant occurredAt) {
        this.id = id;
        this.paymentId = paymentId;
        this.provider = provider;
        this.providerEventId = providerEventId;
        this.payloadDigest = payloadDigest;
        this.eventType = eventType;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
}
