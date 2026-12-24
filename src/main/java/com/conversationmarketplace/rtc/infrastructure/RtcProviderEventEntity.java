package com.conversationmarketplace.rtc.infrastructure;

import com.conversationmarketplace.rtc.contracts.RtcConnectionEventType;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rtc_provider_events", schema = "platform")
public class RtcProviderEventEntity {
    @Id
    private UUID id;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "event_id", nullable = false, length = 160)
    private String eventId;

    @Column(name = "room_id")
    private UUID roomId;

    @Column(name = "participant_ref", length = 160)
    private String participantRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private RtcConnectionEventType eventType;

    @Column(name = "provider_at", nullable = false)
    private Instant providerAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus;

    @Column(name = "payload_digest", nullable = false, length = 128)
    private String payloadDigest;

    @Column(name = "processing_status", nullable = false, length = 32)
    private String processingStatus;

    protected RtcProviderEventEntity() {
    }

    public RtcProviderEventEntity(
            UUID id, String provider, String eventId, UUID roomId, String participantRef,
            RtcConnectionEventType eventType, Instant providerAt, Instant receivedAt,
            String verificationStatus, String payloadDigest, String processingStatus) {
        this.id = id;
        this.provider = provider;
        this.eventId = eventId;
        this.roomId = roomId;
        this.participantRef = participantRef;
        this.eventType = eventType;
        this.providerAt = providerAt;
        this.receivedAt = receivedAt;
        this.verificationStatus = verificationStatus;
        this.payloadDigest = payloadDigest;
        this.processingStatus = processingStatus;
    }

    public UUID getId() { return id; }
    public String getPayloadDigest() { return payloadDigest; }
}
