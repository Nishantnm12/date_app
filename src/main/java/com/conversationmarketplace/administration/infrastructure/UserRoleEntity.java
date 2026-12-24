package com.conversationmarketplace.administration.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_roles", schema = "platform")
public class UserRoleEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private RoleEntity role;

    @Column(name = "granted_by")
    private UUID grantedBy;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserRoleEntity() {
    }

    public UserRoleEntity(UUID id, UUID userId, RoleEntity role, UUID grantedBy, String reason, Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.role = role;
        this.grantedBy = grantedBy;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public RoleEntity getRole() { return role; }
    public UUID getGrantedBy() { return grantedBy; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
