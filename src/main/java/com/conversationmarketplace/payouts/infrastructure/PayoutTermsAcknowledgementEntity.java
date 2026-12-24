package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_terms_acknowledgements", schema = "platform")
public class PayoutTermsAcknowledgementEntity {
    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "version_id", nullable = false)
    private UUID versionId;

    @Column(name = "acknowledged_at", nullable = false)
    private Instant acknowledgedAt;

    protected PayoutTermsAcknowledgementEntity() {
    }

    public PayoutTermsAcknowledgementEntity(UUID id, UUID listenerId, UUID versionId, Instant acknowledgedAt) {
        this.id = id;
        this.listenerId = listenerId;
        this.versionId = versionId;
        this.acknowledgedAt = acknowledgedAt;
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public UUID getVersionId() { return versionId; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
}
