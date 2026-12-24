package com.conversationmarketplace.earnings.infrastructure;

import com.conversationmarketplace.earnings.contracts.EarningState;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "listener_earnings", schema = "platform")
public class ListenerEarningEntity {
    @Id
    private UUID id;

    @Column(name = "settlement_id", nullable = false, unique = true)
    private UUID settlementId;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "journal_id", nullable = false, unique = true)
    private UUID journalId;

    @Column(name = "gross_paise", nullable = false)
    private long grossPaise;

    @Column(name = "platform_fee_paise", nullable = false)
    private long platformFeePaise;

    @Column(name = "tax_paise", nullable = false)
    private long taxPaise;

    @Column(name = "net_earning_paise", nullable = false)
    private long netEarningPaise;

    @Column(name = "rate_policy_version", nullable = false, length = 32)
    private String ratePolicyVersion;

    @Column(name = "calculation_version", nullable = false, length = 32)
    private String calculationVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private EarningState state;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected ListenerEarningEntity() {
    }

    public ListenerEarningEntity(
            UUID id,
            UUID settlementId,
            UUID sessionId,
            UUID listenerId,
            UUID journalId,
            long grossPaise,
            long platformFeePaise,
            long taxPaise,
            long netEarningPaise,
            String ratePolicyVersion,
            String calculationVersion,
            EarningState state,
            Instant now) {
        this.id = id;
        this.settlementId = settlementId;
        this.sessionId = sessionId;
        this.listenerId = listenerId;
        this.journalId = journalId;
        this.grossPaise = grossPaise;
        this.platformFeePaise = platformFeePaise;
        this.taxPaise = taxPaise;
        this.netEarningPaise = netEarningPaise;
        this.ratePolicyVersion = ratePolicyVersion;
        this.calculationVersion = calculationVersion;
        this.state = state;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getSettlementId() { return settlementId; }
    public UUID getSessionId() { return sessionId; }
    public UUID getListenerId() { return listenerId; }
    public UUID getJournalId() { return journalId; }
    public long getGrossPaise() { return grossPaise; }
    public long getPlatformFeePaise() { return platformFeePaise; }
    public long getTaxPaise() { return taxPaise; }
    public long getNetEarningPaise() { return netEarningPaise; }
    public String getRatePolicyVersion() { return ratePolicyVersion; }
    public String getCalculationVersion() { return calculationVersion; }
    public EarningState getState() { return state; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setState(EarningState state) { this.state = state; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
