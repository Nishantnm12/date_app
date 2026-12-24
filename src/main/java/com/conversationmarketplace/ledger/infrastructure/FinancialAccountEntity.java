package com.conversationmarketplace.ledger.infrastructure;

import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "financial_accounts", schema = "platform")
public class FinancialAccountEntity {
    @Id
    private UUID id;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 24)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "normal_side", nullable = false, length = 8)
    private EntrySide normalSide;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FinancialAccountEntity() {
    }

    public FinancialAccountEntity(
            UUID id, UUID ownerUserId, String code, String currency,
            AccountType accountType, EntrySide normalSide, Instant createdAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.code = code;
        this.currency = currency;
        this.accountType = accountType;
        this.normalSide = normalSide;
        this.status = "ACTIVE";
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public String getCode() { return code; }
    public String getCurrency() { return currency; }
    public AccountType getAccountType() { return accountType; }
    public EntrySide getNormalSide() { return normalSide; }
    public String getStatus() { return status; }
}
