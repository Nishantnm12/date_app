package com.conversationmarketplace.applications.domain;

import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ApplicationLifecycleRulesTest {
    @Test
    void enforcesAdultAgeSelfApprovalAndTransitions() {
        assertThatThrownBy(() -> ApplicationLifecycleRules.validateDeclaredAge(17))
                .hasMessage("ADULT_ELIGIBILITY_REQUIRED");
        assertThatCode(() -> ApplicationLifecycleRules.validateDeclaredAge(18)).doesNotThrowAnyException();

        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> ApplicationLifecycleRules.validateReviewerDecision(id, id, "Self approve"))
                .hasMessage("SELF_APPROVAL_FORBIDDEN");
        assertThat(ApplicationLifecycleRules.canSubmit(ListenerApplicationStatus.DRAFT)).isTrue();
        assertThat(ApplicationLifecycleRules.canSubmit(ListenerApplicationStatus.SUBMITTED)).isFalse();
        assertThat(ApplicationLifecycleRules.canDecide(ListenerApplicationStatus.SUBMITTED)).isTrue();
    }
}
