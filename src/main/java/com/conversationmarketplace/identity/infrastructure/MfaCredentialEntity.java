package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mfa_credentials", schema = "platform")
public class MfaCredentialEntity {
    public static final String TYPE_TOTP = "TOTP";

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "type", nullable = false, length = 32)
    private String type;

    @Column(name = "credential_ref", nullable = false, length = 128)
    private String credentialRef;

    @Column(name = "encrypted_secret", nullable = false)
    private String encryptedSecret;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MfaCredentialEntity() {
    }

    public MfaCredentialEntity(
            UUID id,
            UUID userId,
            String type,
            String credentialRef,
            String encryptedSecret,
            Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.credentialRef = credentialRef;
        this.encryptedSecret = encryptedSecret;
        this.verified = false;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getType() { return type; }
    public String getCredentialRef() { return credentialRef; }
    public String getEncryptedSecret() { return encryptedSecret; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
}
