package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "listener_tags", schema = "platform")
public class ListenerTagEntity {
    @EmbeddedId
    private ListenerTagId id;

    protected ListenerTagEntity() {
    }

    public ListenerTagEntity(UUID listenerId, UUID tagId) {
        this.id = new ListenerTagId(listenerId, tagId);
    }

    public ListenerTagId getId() { return id; }

    @Embeddable
    public record ListenerTagId(
            @Column(name = "listener_id", nullable = false) UUID listenerId,
            @Column(name = "tag_id", nullable = false) UUID tagId
    ) implements Serializable {
    }
}
