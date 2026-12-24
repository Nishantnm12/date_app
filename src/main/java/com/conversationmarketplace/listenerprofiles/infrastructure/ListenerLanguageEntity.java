package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "listener_languages", schema = "platform")
public class ListenerLanguageEntity {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";

    @Id
    private UUID id;

    @Column(name = "listener_id", nullable = false)
    private UUID listenerId;

    @Column(name = "language_id", nullable = false)
    private UUID languageId;

    @Column(name = "dialect_id")
    private UUID dialectId;

    @Column(name = "qualification_status", nullable = false, length = 32)
    private String qualificationStatus;

    protected ListenerLanguageEntity() {
    }

    public ListenerLanguageEntity(UUID id, UUID listenerId, UUID languageId, UUID dialectId, String qualificationStatus) {
        this.id = id;
        this.listenerId = listenerId;
        this.languageId = languageId;
        this.dialectId = dialectId;
        this.qualificationStatus = qualificationStatus;
    }

    public UUID getId() { return id; }
    public UUID getListenerId() { return listenerId; }
    public UUID getLanguageId() { return languageId; }
    public UUID getDialectId() { return dialectId; }
    public String getQualificationStatus() { return qualificationStatus; }
    public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }
}
