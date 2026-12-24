package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "customer_tags", schema = "platform")
public class CustomerTagEntity {
    @EmbeddedId
    private CustomerTagId id;

    protected CustomerTagEntity() {
    }

    public CustomerTagEntity(UUID customerId, UUID tagId) {
        this.id = new CustomerTagId(customerId, tagId);
    }

    public CustomerTagId getId() { return id; }

    @Embeddable
    public record CustomerTagId(
            @Column(name = "customer_id", nullable = false) UUID customerId,
            @Column(name = "tag_id", nullable = false) UUID tagId
    ) implements Serializable {
    }
}
