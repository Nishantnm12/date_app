package com.conversationmarketplace.rtc.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rtc_rooms", schema = "platform")
public class RtcRoomEntity {
    public static final String STATUS_PROVISIONED = "PROVISIONED";
    public static final String STATUS_CLOSED = "CLOSED";

    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "provider_room_id", nullable = false, length = 160)
    private String providerRoomId;

    @Column(nullable = false)
    private long epoch;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "audio_only", nullable = false)
    private boolean audioOnly;

    @Column(name = "recording_enabled", nullable = false)
    private boolean recordingEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected RtcRoomEntity() {
    }

    public RtcRoomEntity(UUID id, UUID sessionId, String provider, String providerRoomId, long epoch, Instant createdAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.provider = provider;
        this.providerRoomId = providerRoomId;
        this.epoch = epoch;
        this.status = STATUS_PROVISIONED;
        this.audioOnly = true;
        this.recordingEnabled = false;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public String getProvider() { return provider; }
    public String getProviderRoomId() { return providerRoomId; }
    public long getEpoch() { return epoch; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isAudioOnly() { return audioOnly; }
    public boolean isRecordingEnabled() { return recordingEnabled; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
}
