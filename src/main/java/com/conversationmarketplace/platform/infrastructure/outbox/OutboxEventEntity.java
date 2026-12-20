package com.conversationmarketplace.platform.infrastructure.outbox;

import com.conversationmarketplace.platform.contracts.OutboxEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events", schema = "platform")
class OutboxEventEntity {
    @Id private UUID id;
    @Column(nullable = false, length = 64) private String aggregateType;
    @Column(nullable = false) private UUID aggregateId;
    @Column(nullable = false, length = 128) private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private String payload;
    @Column(nullable = false) private Instant occurredAt;

    protected OutboxEventEntity() { }

    OutboxEventEntity(OutboxEvent event) {
        id = event.id();
        aggregateType = event.aggregateType();
        aggregateId = event.aggregateId();
        eventType = event.eventType();
        payload = event.payload();
        occurredAt = event.occurredAt();
    }
}
