package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "compliance_approvals", schema = "platform")
public class ComplianceApprovalEntity {
    @Id
    private UUID id;

    @Column(nullable = false, length = 64)
    private String scope;

    @Column(nullable = false, length = 32)
    private String version;

    @Column(name = "evidence_ref", nullable = false, length = 255)
    private String evidenceRef;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean active;

    protected ComplianceApprovalEntity() {
    }

    public UUID getId() { return id; }
    public String getScope() { return scope; }
    public String getVersion() { return version; }
    public String getEvidenceRef() { return evidenceRef; }
    public Instant getEffectiveAt() { return effectiveAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isActive() { return active; }
}
