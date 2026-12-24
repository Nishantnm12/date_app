package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout_beneficiaries", schema = "platform")
public class PayoutBeneficiaryEntity {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_VERIFIED = "VERIFIED";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "destination_token", nullable = false, length = 160)
    private String destinationToken;

    @Column(name = "masked_destination", nullable = false, length = 64)
    private String maskedDestination;

    @Column(name = "identity_status", nullable = false, length = 32)
    private String identityStatus;

    @Column(name = "bank_upi_status", nullable = false, length = 32)
    private String bankUpiStatus;

    @Column(name = "tax_check_status", nullable = false, length = 32)
    private String taxCheckStatus;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected PayoutBeneficiaryEntity() {
    }

    public PayoutBeneficiaryEntity(
            UUID id,
            UUID listenerId,
            String provider,
            String destinationToken,
            String maskedDestination,
            String identityStatus,
            String bankUpiStatus,
            String taxCheckStatus,
            Instant verifiedAt,
            Instant now) {
        this.id = id;
        this.listenerId = listenerId;
        this.provider = provider;
        this.destinationToken = destinationToken;
        this.maskedDestination = maskedDestination;
        this.identityStatus = identityStatus;
        this.bankUpiStatus = bankUpiStatus;
        this.taxCheckStatus = taxCheckStatus;
        this.verifiedAt = verifiedAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isFullyVerified() {
        return STATUS_VERIFIED.equals(identityStatus)
                && STATUS_VERIFIED.equals(bankUpiStatus)
                && STATUS_VERIFIED.equals(taxCheckStatus);
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public String getProvider() { return provider; }
    public String getDestinationToken() { return destinationToken; }
    public String getMaskedDestination() { return maskedDestination; }
    public String getIdentityStatus() { return identityStatus; }
    public String getBankUpiStatus() { return bankUpiStatus; }
    public String getTaxCheckStatus() { return taxCheckStatus; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
