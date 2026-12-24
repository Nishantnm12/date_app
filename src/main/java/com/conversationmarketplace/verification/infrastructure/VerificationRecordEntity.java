package com.conversationmarketplace.verification.infrastructure;

import com.conversationmarketplace.verification.contracts.VerificationStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verification_records", schema = "platform")
public class VerificationRecordEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "provider_reference", nullable = false, length = 160)
    private String providerReference;

    @Column(name = "hosted_session_url", length = 512)
    private String hostedSessionUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private VerificationStatus status;

    @Column(name = "age_over_18", nullable = false)
    private boolean ageOver18;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "reason_code", length = 64)
    private String reasonCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected VerificationRecordEntity() {
    }

    public VerificationRecordEntity(
            UUID id,
            UUID userId,
            UUID applicationId,
            String provider,
            String providerReference,
            String hostedSessionUrl,
            Instant now) {
        this.id = id;
        this.userId = userId;
        this.applicationId = applicationId;
        this.provider = provider;
        this.providerReference = providerReference;
        this.hostedSessionUrl = hostedSessionUrl;
        this.status = VerificationStatus.PENDING;
        this.ageOver18 = false;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getApplicationId() { return applicationId; }
    public String getProvider() { return provider; }
    public String getProviderReference() { return providerReference; }
    public String getHostedSessionUrl() { return hostedSessionUrl; }
    public VerificationStatus getStatus() { return status; }
    public void setStatus(VerificationStatus status) { this.status = status; }
    public boolean isAgeOver18() { return ageOver18; }
    public void setAgeOver18(boolean ageOver18) { this.ageOver18 = ageOver18; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
