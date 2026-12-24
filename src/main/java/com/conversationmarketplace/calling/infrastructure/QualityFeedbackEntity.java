package com.conversationmarketplace.calling.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quality_feedback", schema = "platform")
public class QualityFeedbackEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(nullable = false)
    private int rating;

    @Column(length = 500)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected QualityFeedbackEntity() {
    }

    public QualityFeedbackEntity(UUID id, UUID sessionId, UUID authorId, int rating, String comment, Instant createdAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.authorId = authorId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public UUID getAuthorId() { return authorId; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
