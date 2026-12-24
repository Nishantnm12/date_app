package com.conversationmarketplace.reporting.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ReportingRulesTest {
    @Test
    void validatesDistinctParticipantsAndDescriptionBounds() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> ReportingRules.validateDistinctParticipants(id, id, "SELF_BLOCK_FORBIDDEN"))
                .hasMessage("SELF_BLOCK_FORBIDDEN");
        assertThatThrownBy(() -> ReportingRules.validateDescription("short"))
                .hasMessage("REPORT_DESCRIPTION_LENGTH_INVALID");
        assertThat(ReportingRules.validateDescription("  Listener solicited off-platform payment  "))
                .isEqualTo("Listener solicited off-platform payment");
    }
}
