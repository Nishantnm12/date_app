package com.conversationmarketplace.ledger.infrastructure;

import com.conversationmarketplace.ledger.contracts.EntrySide;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries", schema = "platform")
public class LedgerEntryEntity {
    @Id
    private UUID id;

    @Column(name = "journal_id", nullable = false)
    private UUID journalId;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private EntrySide side;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntryEntity() {
    }

    public LedgerEntryEntity(
            UUID id, UUID journalId, int lineNo, UUID accountId,
            EntrySide side, long amountPaise, String currency, Instant createdAt) {
        this.id = id;
        this.journalId = journalId;
        this.lineNo = lineNo;
        this.accountId = accountId;
        this.side = side;
        this.amountPaise = amountPaise;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getJournalId() { return journalId; }
    public int getLineNo() { return lineNo; }
    public UUID getAccountId() { return accountId; }
    public EntrySide getSide() { return side; }
    public long getAmountPaise() { return amountPaise; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
