package com.conversationmarketplace.training.contracts;

import java.util.UUID;

/** Cross-module contract for checking training and scenario assessment completion. */
public interface TrainingContract {
    boolean hasCompletedAllRequiredTrainingAndAssessments(UUID applicationId);
}
