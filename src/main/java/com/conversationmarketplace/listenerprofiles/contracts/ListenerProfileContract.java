package com.conversationmarketplace.listenerprofiles.contracts;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Cross-module contract for listener profile activation, qualifications, voice intros, and rates. */
public interface ListenerProfileContract {
    record DialectSelection(UUID languageId, UUID dialectId) {
    }

    void upsertApplicantQualifications(
            UUID listenerId,
            UUID applicationId,
            String displayName,
            String bio,
            UUID avatarId,
            Collection<UUID> languageIds,
            Collection<DialectSelection> dialects,
            Collection<UUID> intentIds,
            Collection<UUID> styleIds,
            Collection<UUID> tagIds);

    boolean hasRequiredQualifications(UUID listenerId);

    boolean hasCleanVoiceIntro(UUID applicationId);

    boolean hasApprovedVoiceIntro(UUID applicationId);

    void activateApprovedListener(
            UUID reviewerId,
            UUID listenerId,
            UUID applicationId,
            String displayName,
            String bio,
            UUID avatarId,
            long initialRatePaisePerMinute,
            String ratePolicyVersion,
            String reason);

    void suspendListener(UUID actorId, UUID listenerId, String reason);

    Optional<ListenerProfileSnapshot> findPublicProfile(UUID listenerId, Instant at);

    List<ListenerProfileSnapshot> listActiveProfiles(Instant at);
}
