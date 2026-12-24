package com.conversationmarketplace.users.infrastructure;

import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.AdultStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "platform")
public class UserEntity {
    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_state", nullable = false, length = 32)
    private AccountState accountState;

    @Enumerated(EnumType.STRING)
    @Column(name = "adult_status", nullable = false, length = 32)
    private AdultStatus adultStatus;

    @Column(name = "adult_verified_at")
    private Instant adultVerifiedAt;

    @Column(name = "eligibility_version", nullable = false)
    private long eligibilityVersion;

    @Column(name = "display_name", length = 80)
    private String displayName;

    @Column(name = "locale", nullable = false, length = 16)
    private String locale;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected UserEntity() {
    }

    public UserEntity(UUID id, Instant now) {
        this.id = id;
        this.accountState = AccountState.ONBOARDING;
        this.adultStatus = AdultStatus.UNKNOWN;
        this.eligibilityVersion = 0L;
        this.locale = "en-IN";
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public AccountState getAccountState() { return accountState; }
    public void setAccountState(AccountState accountState) { this.accountState = accountState; }
    public AdultStatus getAdultStatus() { return adultStatus; }
    public void setAdultStatus(AdultStatus adultStatus) { this.adultStatus = adultStatus; }
    public Instant getAdultVerifiedAt() { return adultVerifiedAt; }
    public void setAdultVerifiedAt(Instant adultVerifiedAt) { this.adultVerifiedAt = adultVerifiedAt; }
    public long getEligibilityVersion() { return eligibilityVersion; }
    public void incrementEligibilityVersion() { this.eligibilityVersion += 1; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
}
