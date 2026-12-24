package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "customer_languages", schema = "platform")
public class CustomerLanguageEntity {
    @EmbeddedId
    private CustomerLanguageId id;

    protected CustomerLanguageEntity() {
    }

    public CustomerLanguageEntity(UUID customerId, UUID languageId) {
        this.id = new CustomerLanguageId(customerId, languageId);
    }

    public CustomerLanguageId getId() { return id; }

    @Embeddable
    public record CustomerLanguageId(
            @Column(name = "customer_id", nullable = false) UUID customerId,
            @Column(name = "language_id", nullable = false) UUID languageId
    ) implements Serializable {
    }
}
