package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "listener_styles", schema = "platform")
public class ListenerStyleEntity {
    @EmbeddedId
    private ListenerStyleId id;

    protected ListenerStyleEntity() {
    }

    public ListenerStyleEntity(UUID listenerId, UUID styleId) {
        this.id = new ListenerStyleId(listenerId, styleId);
    }

    public ListenerStyleId getId() { return id; }

    @Embeddable
    public record ListenerStyleId(
            @Column(name = "listener_id", nullable = false) UUID listenerId,
            @Column(name = "style_id", nullable = false) UUID styleId
    ) implements Serializable {
    }
}
