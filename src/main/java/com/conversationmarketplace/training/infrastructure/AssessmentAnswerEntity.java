package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "assessment_answers", schema = "platform")
public class AssessmentAnswerEntity {
    @EmbeddedId
    private AnswerId id;

    @Column(name = "selected_option_id", nullable = false)
    private UUID selectedOptionId;

    protected AssessmentAnswerEntity() {
    }

    public AssessmentAnswerEntity(UUID attemptId, UUID questionId, UUID selectedOptionId) {
        this.id = new AnswerId(attemptId, questionId);
        this.selectedOptionId = selectedOptionId;
    }

    public AnswerId getId() { return id; }
    public UUID getSelectedOptionId() { return selectedOptionId; }

    @Embeddable
    public record AnswerId(
            @Column(name = "attempt_id", nullable = false) UUID attemptId,
            @Column(name = "question_id", nullable = false) UUID questionId
    ) implements Serializable {
    }
}
