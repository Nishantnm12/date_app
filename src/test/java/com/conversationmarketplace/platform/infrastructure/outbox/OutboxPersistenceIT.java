package com.conversationmarketplace.platform.infrastructure.outbox;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class OutboxPersistenceIT extends IntegrationTestSupport {
    @Autowired EventOutbox outbox;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;

    @Test void persistsJsonAndUtcMetadata() {
        OutboxEvent event = event("{\"safe\":true}");
        new TransactionTemplate(transactions).executeWithoutResult(status -> outbox.append(event));
        assertThat(jdbc.queryForObject("select payload->>'safe' from platform.outbox_events where id=?", String.class, event.id())).isEqualTo("true");
        assertThat(jdbc.queryForObject("select occurred_at from platform.outbox_events where id=?", java.time.OffsetDateTime.class, event.id()).toInstant()).isEqualTo(event.occurredAt());
        assertThat(jdbc.queryForObject("select aggregate_id from platform.outbox_events where id=?", UUID.class, event.id())).isEqualTo(event.aggregateId());
    }
    @Test void rollsBackOutboxWithBusinessTransaction() {
        OutboxEvent event = event("{}");
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            outbox.append(event); throw new IllegalStateException("simulate business rollback");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("select count(*) from platform.outbox_events where id=?", Long.class, event.id())).isZero();
    }
    @Test void refusesAppendWithoutCallerTransaction() {
        assertThatThrownBy(() -> outbox.append(event("{}"))).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    }
    @Test void duplicateCannotOverwriteOriginalEvent() {
        OutboxEvent event = event("{\"original\":true}");
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> outbox.append(event));
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> outbox.append(event))).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("select count(*) from platform.outbox_events where id=?", Long.class, event.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select payload->>'original' from platform.outbox_events where id=?", String.class, event.id())).isEqualTo("true");
    }
    @ParameterizedTest @ValueSource(strings = {"[]", "null", "{", "42", "{} {}"})
    void rejectsInvalidOrNonobjectPayload(String payload) {
        OutboxEvent invalid = event(payload);
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> outbox.append(invalid)))
                .isInstanceOf(org.springframework.dao.InvalidDataAccessApiUsageException.class)
                .hasRootCauseInstanceOf(IllegalArgumentException.class);
        assertThat(jdbc.queryForObject("select count(*) from platform.outbox_events where id=?", Long.class, invalid.id())).isZero();
    }
    @Test void runtimeRoleCannotMutateOrDeleteEventsOrCreateSchema() {
        OutboxEvent event = event("{}");
        new TransactionTemplate(transactions).executeWithoutResult(status -> outbox.append(event));
        assertThatThrownBy(() -> jdbc.update("delete from platform.outbox_events where id=?", event.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update platform.outbox_events set attempts=1 where id=?", event.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.execute("create table platform.forbidden_table(id integer)")).isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
    private OutboxEvent event(String json) {
        return new OutboxEvent(UUID.randomUUID(), "foundation_test", UUID.randomUUID(), "foundation.test", json, Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
    }
}
