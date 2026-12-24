package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "assessment_questions", schema = "platform")
public class AssessmentQuestionEntity {
    @Id
    private UUID id;

    @Column(name = "assessment_id", nullable = false)
    private UUID assessmentId;

    @Column(name = "question_order", nullable = false)
    private int questionOrder;

    @Column(name = "scenario_prompt", nullable = false)
    private String scenarioPrompt;

    protected AssessmentQuestionEntity() {
    }

    public AssessmentQuestionEntity(UUID id, UUID assessmentId, int questionOrder, String scenarioPrompt) {
        this.id = id;
        this.assessmentId = assessmentId;
        this.questionOrder = questionOrder;
        this.scenarioPrompt = scenarioPrompt;
    }

    public UUID getId() { return id; }
    public UUID getAssessmentId() { return assessmentId; }
    public int getQuestionOrder() { return questionOrder; }
    public String getScenarioPrompt() { return scenarioPrompt; }
}
