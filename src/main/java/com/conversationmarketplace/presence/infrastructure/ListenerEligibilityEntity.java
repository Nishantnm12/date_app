package com.conversationmarketplace.presence.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "listener_eligibility", schema = "platform")
public class ListenerEligibilityEntity {
    @Id
    @Column(name = "listener_id")
    private UUID listenerId;

    @Column(name = "available_intent", nullable = false)
    private boolean availableIntent;

    @Column(name = "active_reservation_session_id")
    private UUID activeReservationSessionId;

    @Column(name = "reservation_expires_at")
    private Instant reservationExpiresAt;

    @Column(name = "status_version", nullable = false)
    private long statusVersion;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ListenerEligibilityEntity() {
    }

    public ListenerEligibilityEntity(UUID listenerId, boolean availableIntent, Instant now) {
        this.listenerId = listenerId;
        this.availableIntent = availableIntent;
        this.statusVersion = 0L;
        this.updatedAt = now;
    }

    public UUID getListenerId() { return listenerId; }
    public boolean isAvailableIntent() { return availableIntent; }
    public void setAvailableIntent(boolean availableIntent) { this.availableIntent = availableIntent; }
    public UUID getActiveReservationSessionId() { return activeReservationSessionId; }
    public void setActiveReservationSessionId(UUID activeReservationSessionId) { this.activeReservationSessionId = activeReservationSessionId; }
    public Instant getReservationExpiresAt() { return reservationExpiresAt; }
    public void setReservationExpiresAt(Instant reservationExpiresAt) { this.reservationExpiresAt = reservationExpiresAt; }
    public long getStatusVersion() { return statusVersion; }
    public void incrementStatusVersion() { this.statusVersion += 1; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
