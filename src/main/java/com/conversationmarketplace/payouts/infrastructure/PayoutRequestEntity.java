package com.conversationmarketplace.payouts.infrastructure;

import com.conversationmarketplace.payouts.contracts.PayoutState;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_requests", schema = "platform")
public class PayoutRequestEntity {
    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "beneficiary_id", nullable = false)
    private UUID beneficiaryId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PayoutState state;

    @Column(name = "idempotency_key", nullable = false, length = 160)
    private String idempotencyKey;

    @Column(name = "request_digest", nullable = false, length = 128)
    private String requestDigest;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "decision_reason", length = 255)
    private String decisionReason;

    @Column(length = 64)
    private String provider;

    @Column(name = "latest_transfer_ref", length = 160)
    private String latestTransferRef;

    @Column(name = "reserve_journal_id", unique = true)
    private UUID reserveJournalId;

    @Column(name = "settlement_journal_id", unique = true)
    private UUID settlementJournalId;

    @Column(name = "reversal_journal_id", unique = true)
    private UUID reversalJournalId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected PayoutRequestEntity() {
    }

    public PayoutRequestEntity(
            UUID id,
            UUID listenerId,
            UUID beneficiaryId,
            long amountPaise,
            String currency,
            String provider,
            String idempotencyKey,
            String requestDigest,
            UUID reserveJournalId,
            Instant now) {
        this.id = id;
        this.listenerId = listenerId;
        this.beneficiaryId = beneficiaryId;
        this.amountPaise = amountPaise;
        this.currency = currency;
        this.state = PayoutState.REQUESTED;
        this.provider = provider;
        this.idempotencyKey = idempotencyKey;
        this.requestDigest = requestDigest;
        this.reserveJournalId = reserveJournalId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public UUID getBeneficiaryId() { return beneficiaryId; }
    public long getAmountPaise() { return amountPaise; }
    public String getCurrency() { return currency; }
    public PayoutState getState() { return state; }
    public void setState(PayoutState state) { this.state = state; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestDigest() { return requestDigest; }
    public UUID getReviewerId() { return reviewerId; }
    public void setReviewerId(UUID reviewerId) { this.reviewerId = reviewerId; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getProvider() { return provider; }
    public String getLatestTransferRef() { return latestTransferRef; }
    public void setLatestTransferRef(String latestTransferRef) { this.latestTransferRef = latestTransferRef; }
    public UUID getReserveJournalId() { return reserveJournalId; }
    public UUID getSettlementJournalId() { return settlementJournalId; }
    public void setSettlementJournalId(UUID settlementJournalId) { this.settlementJournalId = settlementJournalId; }
    public UUID getReversalJournalId() { return reversalJournalId; }
    public void setReversalJournalId(UUID reversalJournalId) { this.reversalJournalId = reversalJournalId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
