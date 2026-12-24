package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "active_participants", schema = "platform")
public class ActiveParticipantEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(nullable = false, length = 16)
    private String role;

    @Column(name = "reservation_epoch", nullable = false)
    private long reservationEpoch;

    @Column(name = "reserved_at", nullable = false)
    private Instant reservedAt;

    protected ActiveParticipantEntity() {
    }

    public ActiveParticipantEntity(UUID userId, UUID sessionId, String role, long reservationEpoch, Instant reservedAt) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.role = role;
        this.reservationEpoch = reservationEpoch;
        this.reservedAt = reservedAt;
    }

    public UUID getUserId() { return userId; }
    public UUID getSessionId() { return sessionId; }
    public String getRole() { return role; }
    public long getReservationEpoch() { return reservationEpoch; }
}
