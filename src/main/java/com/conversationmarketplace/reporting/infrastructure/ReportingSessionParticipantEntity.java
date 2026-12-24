package com.conversationmarketplace.reporting.infrastructure;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "reporting_session_participants", schema = "platform")
public class ReportingSessionParticipantEntity {
    @EmbeddedId
    private ParticipantKey id;

    @Column(nullable = false, length = 16)
    private String role;

    protected ReportingSessionParticipantEntity() {
    }

    public ReportingSessionParticipantEntity(UUID sessionId, UUID userId, String role) {
        this.id = new ParticipantKey(sessionId, userId);
        this.role = role;
    }

    public ParticipantKey getId() { return id; }
    public String getRole() { return role; }

    @Embeddable
    public record ParticipantKey(
            @Column(name = "session_id", nullable = false) UUID sessionId,
            @Column(name = "user_id", nullable = false) UUID userId
    ) implements Serializable {
    }
}
