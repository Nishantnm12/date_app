package com.conversationmarketplace.platform.contracts;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class OutboxEventTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n"})
    void rejectsMissingAggregateType(String invalid) {
        assertThatIllegalArgumentException().isThrownBy(() -> new OutboxEvent(UUID.randomUUID(), invalid,
                UUID.randomUUID(), "test.occurred", "{}", Instant.now()));
    }

    @Test void boundsMetadataAndPayload() {
        assertThatIllegalArgumentException().isThrownBy(() -> event("x".repeat(129), "{}"));
        assertThatIllegalArgumentException().isThrownBy(() -> event("test.occurred", "x".repeat(65537)));
    }

    @Test void requiresIdentityAndTime() {
        assertThatNullPointerException().isThrownBy(() -> new OutboxEvent(null, "test", UUID.randomUUID(), "test", "{}", Instant.now()));
        assertThatNullPointerException().isThrownBy(() -> new OutboxEvent(UUID.randomUUID(), "test", UUID.randomUUID(), "test", "{}", null));
    }

    private OutboxEvent event(String type, String payload) {
        return new OutboxEvent(UUID.randomUUID(), "test", UUID.randomUUID(), type, payload, Instant.now());
    }
}
