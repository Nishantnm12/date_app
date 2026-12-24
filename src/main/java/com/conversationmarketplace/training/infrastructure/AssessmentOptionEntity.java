package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "assessment_options", schema = "platform")
public class AssessmentOptionEntity {
    @Id
    private UUID id;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(name = "option_order", nullable = false)
    private int optionOrder;

    @Column(name = "option_text", nullable = false)
    private String optionText;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    protected AssessmentOptionEntity() {
    }

    public AssessmentOptionEntity(UUID id, UUID questionId, int optionOrder, String optionText, boolean correct) {
        this.id = id;
        this.questionId = questionId;
        this.optionOrder = optionOrder;
        this.optionText = optionText;
        this.correct = correct;
    }

    public UUID getId() { return id; }
    public UUID getQuestionId() { return questionId; }
    public int getOptionOrder() { return optionOrder; }
    public String getOptionText() { return optionText; }
    public boolean isCorrect() { return correct; }
}
