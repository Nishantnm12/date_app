package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "customer_dialects", schema = "platform")
public class CustomerDialectEntity {
    @EmbeddedId
    private CustomerDialectId id;

    @Column(name = "language_id", nullable = false)
    private UUID languageId;

    protected CustomerDialectEntity() {
    }

    public CustomerDialectEntity(UUID customerId, UUID languageId, UUID dialectId) {
        this.id = new CustomerDialectId(customerId, dialectId);
        this.languageId = languageId;
    }

    public CustomerDialectId getId() { return id; }
    public UUID getLanguageId() { return languageId; }

    @Embeddable
    public record CustomerDialectId(
            @Column(name = "customer_id", nullable = false) UUID customerId,
            @Column(name = "dialect_id", nullable = false) UUID dialectId
    ) implements Serializable {
    }
}
