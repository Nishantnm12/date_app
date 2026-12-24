package com.conversationmarketplace.rtc.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rtc_connections", schema = "platform")
public class RtcConnectionEntity {
    @Id
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "connection_epoch", nullable = false)
    private long connectionEpoch;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    protected RtcConnectionEntity() {
    }

    public RtcConnectionEntity(UUID id, UUID roomId, UUID userId, long connectionEpoch, Instant joinedAt) {
        this.id = id;
        this.roomId = roomId;
        this.userId = userId;
        this.connectionEpoch = connectionEpoch;
        this.joinedAt = joinedAt;
    }

    public UUID getId() { return id; }
    public UUID getRoomId() { return roomId; }
    public UUID getUserId() { return userId; }
    public long getConnectionEpoch() { return connectionEpoch; }
    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLeftAt() { return leftAt; }
    public void setLeftAt(Instant leftAt) { this.leftAt = leftAt; }
}
