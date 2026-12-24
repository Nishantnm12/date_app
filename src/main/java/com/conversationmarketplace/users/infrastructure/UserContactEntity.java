package com.conversationmarketplace.users.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_contacts", schema = "platform")
public class UserContactEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "phone_ciphertext", nullable = false)
    private String phoneCiphertext;

    @Column(name = "phone_lookup_digest", nullable = false, unique = true, length = 128)
    private String phoneLookupDigest;

    @Column(name = "key_version", nullable = false)
    private int keyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserContactEntity() {
    }

    public UserContactEntity(UUID id, UUID userId, String phoneCiphertext, String phoneLookupDigest, int keyVersion, Instant now) {
        this.id = id;
        this.userId = userId;
        this.phoneCiphertext = phoneCiphertext;
        this.phoneLookupDigest = phoneLookupDigest;
        this.keyVersion = keyVersion;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getPhoneCiphertext() { return phoneCiphertext; }
    public String getPhoneLookupDigest() { return phoneLookupDigest; }
    public int getKeyVersion() { return keyVersion; }
}
