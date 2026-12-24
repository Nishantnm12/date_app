package com.conversationmarketplace.ledger.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_balances", schema = "platform")
public class AccountBalanceEntity {
    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "debit_total_paise", nullable = false)
    private long debitTotalPaise;

    @Column(name = "credit_total_paise", nullable = false)
    private long creditTotalPaise;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected AccountBalanceEntity() {
    }

    public AccountBalanceEntity(UUID accountId, Instant now) {
        this.accountId = accountId;
        this.debitTotalPaise = 0L;
        this.creditTotalPaise = 0L;
        this.updatedAt = now;
    }

    public UUID getAccountId() { return accountId; }
    public long getDebitTotalPaise() { return debitTotalPaise; }
    public void setDebitTotalPaise(long debitTotalPaise) { this.debitTotalPaise = debitTotalPaise; }
    public long getCreditTotalPaise() { return creditTotalPaise; }
    public void setCreditTotalPaise(long creditTotalPaise) { this.creditTotalPaise = creditTotalPaise; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
