package com.conversationmarketplace.calling.infrastructure;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sessions", schema = "platform")
public class SessionEntity {
    public static final String SETTLEMENT_PENDING = "PENDING";
    public static final String SETTLEMENT_SETTLED = "SETTLED";

    @Id
    private UUID id;

    @Column(name = "quote_id", nullable = false, unique = true)
    private UUID quoteId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "intent_id", nullable = false)
    private UUID intentId;

    @Column(name = "language_id", nullable = false)
    private UUID languageId;

    @Column(name = "dialect_id")
    private UUID dialectId;

    @Column(name = "style_id")
    private UUID styleId;

    @Column(name = "idempotency_key", nullable = false, length = 160)
    private String idempotencyKey;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CallSessionState state;

    @Column(length = 64)
    private String outcome;

    @Column(name = "room_epoch", nullable = false)
    private long roomEpoch;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "ring_deadline")
    private Instant ringDeadline;

    @Column(name = "connect_deadline")
    private Instant connectDeadline;

    @Column(name = "reconnect_deadline")
    private Instant reconnectDeadline;

    @Column(name = "connected_at")
    private Instant connectedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "stop_fence_at")
    private Instant stopFenceAt;

    @Column(name = "termination_reason", length = 128)
    private String terminationReason;

    @Column(name = "settlement_status", nullable = false, length = 32)
    private String settlementStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected SessionEntity() {
    }

    public SessionEntity(
            UUID id, UUID quoteId, UUID customerId, UUID listenerId, UUID intentId,
            UUID languageId, UUID dialectId, UUID styleId, String idempotencyKey,
            String requestDigest, Instant now) {
        this.id = id;
        this.quoteId = quoteId;
        this.customerId = customerId;
        this.listenerId = listenerId;
        this.intentId = intentId;
        this.languageId = languageId;
        this.dialectId = dialectId;
        this.styleId = styleId;
        this.idempotencyKey = idempotencyKey;
        this.requestDigest = requestDigest;
        this.state = CallSessionState.REQUESTED;
        this.roomEpoch = 0L;
        this.requestedAt = now;
        this.settlementStatus = SETTLEMENT_PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getQuoteId() { return quoteId; }
    public UUID getCustomerId() { return customerId; }
    public UUID getListenerId() { return listenerId; }
    public UUID getIntentId() { return intentId; }
    public UUID getLanguageId() { return languageId; }
    public String getRequestDigest() { return requestDigest; }
    public CallSessionState getState() { return state; }
    public void setState(CallSessionState state) { this.state = state; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public long getRoomEpoch() { return roomEpoch; }
    public void setRoomEpoch(long roomEpoch) { this.roomEpoch = roomEpoch; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getRingDeadline() { return ringDeadline; }
    public void setRingDeadline(Instant ringDeadline) { this.ringDeadline = ringDeadline; }
    public Instant getConnectDeadline() { return connectDeadline; }
    public void setConnectDeadline(Instant connectDeadline) { this.connectDeadline = connectDeadline; }
    public Instant getReconnectDeadline() { return reconnectDeadline; }
    public void setReconnectDeadline(Instant reconnectDeadline) { this.reconnectDeadline = reconnectDeadline; }
    public Instant getConnectedAt() { return connectedAt; }
    public void setConnectedAt(Instant connectedAt) { this.connectedAt = connectedAt; }
    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }
    public Instant getStopFenceAt() { return stopFenceAt; }
    public void setStopFenceAt(Instant stopFenceAt) { this.stopFenceAt = stopFenceAt; }
    public String getTerminationReason() { return terminationReason; }
    public void setTerminationReason(String terminationReason) { this.terminationReason = terminationReason; }
    public String getSettlementStatus() { return settlementStatus; }
    public void setSettlementStatus(String settlementStatus) { this.settlementStatus = settlementStatus; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public long getVersion() { return version; }
}
