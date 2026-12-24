package com.conversationmarketplace.presence.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "availability_slots", schema = "platform")
public class AvailabilitySlotEntity {
    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AvailabilitySlotEntity() {
    }

    public AvailabilitySlotEntity(UUID id, UUID listenerId, Instant startsAt, Instant endsAt, String timeZone, Instant createdAt) {
        this.id = id;
        this.listenerId = listenerId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.timeZone = timeZone;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public String getTimeZone() { return timeZone; }
}
