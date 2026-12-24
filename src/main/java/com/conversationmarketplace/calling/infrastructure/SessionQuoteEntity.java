package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_quotes", schema = "platform")
public class SessionQuoteEntity {
    @Id
    private UUID id;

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

    @Column(name = "paise_per_unit", nullable = false)
    private long paisePerUnit;

    @Column(name = "unit_ms", nullable = false)
    private int unitMs;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "billing_policy_version", nullable = false, length = 32)
    private String billingPolicyVersion;

    @Column(name = "tax_policy_version", nullable = false, length = 32)
    private String taxPolicyVersion;

    @Column(name = "disclosure_version", nullable = false, length = 32)
    private String disclosureVersion;

    @Column(name = "authorized_limit_paise", nullable = false)
    private long authorizedLimitPaise;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SessionQuoteEntity() {
    }

    public SessionQuoteEntity(
            UUID id, UUID customerId, UUID listenerId, UUID intentId, UUID languageId,
            UUID dialectId, UUID styleId, long paisePerUnit, int unitMs, String currency,
            String billingPolicyVersion, String taxPolicyVersion, String disclosureVersion,
            long authorizedLimitPaise, Instant expiresAt, Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.listenerId = listenerId;
        this.intentId = intentId;
        this.languageId = languageId;
        this.dialectId = dialectId;
        this.styleId = styleId;
        this.paisePerUnit = paisePerUnit;
        this.unitMs = unitMs;
        this.currency = currency;
        this.billingPolicyVersion = billingPolicyVersion;
        this.taxPolicyVersion = taxPolicyVersion;
        this.disclosureVersion = disclosureVersion;
        this.authorizedLimitPaise = authorizedLimitPaise;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getListenerId() { return listenerId; }
    public UUID getIntentId() { return intentId; }
    public UUID getLanguageId() { return languageId; }
    public UUID getDialectId() { return dialectId; }
    public UUID getStyleId() { return styleId; }
    public long getPaisePerUnit() { return paisePerUnit; }
    public int getUnitMs() { return unitMs; }
    public String getCurrency() { return currency; }
    public String getBillingPolicyVersion() { return billingPolicyVersion; }
    public String getTaxPolicyVersion() { return taxPolicyVersion; }
    public String getDisclosureVersion() { return disclosureVersion; }
    public long getAuthorizedLimitPaise() { return authorizedLimitPaise; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
}
