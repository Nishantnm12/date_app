package com.conversationmarketplace.administration.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RbacRulesTest {
    @Test
    void selfGrantAndGenericListenerGrantAreForbidden() {
        UUID actor = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        assertThatThrownBy(() -> RbacRules.validateGrant(actor, actor, "MODERATOR", "test"))
                .hasMessage("SELF_GRANT_FORBIDDEN");
        assertThatThrownBy(() -> RbacRules.validateGrant(actor, target, "LISTENER", "test"))
                .hasMessage("LISTENER_ROLE_REQUIRES_APPROVAL_WORKFLOW");
        assertThatThrownBy(() -> RbacRules.validateGrant(actor, target, "MODERATOR", "   "))
                .hasMessage("REASON_REQUIRED");
        assertThatCode(() -> RbacRules.validateGrant(actor, target, "MODERATOR", "Approved ops grant"))
                .doesNotThrowAnyException();
    }

    @Test
    void selfRevocationIsForbidden() {
        UUID actor = UUID.randomUUID();
        assertThatThrownBy(() -> RbacRules.validateRevocation(actor, actor, "SUPER_ADMIN", "test"))
                .hasMessage("SELF_REVOCATION_FORBIDDEN");
    }
}
