package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inbox_events", schema = "platform")
public class InboxEventEntity {
    public static final String STATUS_RECEIVED = "RECEIVED";
    public static final String STATUS_PROCESSED = "PROCESSED";
    public static final String STATUS_REJECTED = "REJECTED";

    @Id
    private UUID id;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "event_id", nullable = false, length = 160)
    private String eventId;

    @Column(name = "payload_digest", nullable = false, length = 128)
    private String payloadDigest;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected InboxEventEntity() {
    }

    public InboxEventEntity(UUID id, String provider, String eventId, String payloadDigest, String status, Instant receivedAt) {
        this.id = id;
        this.provider = provider;
        this.eventId = eventId;
        this.payloadDigest = payloadDigest;
        this.status = status;
        this.receivedAt = receivedAt;
    }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPayloadDigest() { return payloadDigest; }
}
