package com.conversationmarketplace.listenerprofiles.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.catalog.contracts.CatalogViews;
import com.conversationmarketplace.listenerprofiles.contracts.*;
import com.conversationmarketplace.listenerprofiles.domain.ListenerProfileRules;
import com.conversationmarketplace.listenerprofiles.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ListenerProfileService implements ListenerProfileContract {
    private static final int DEFAULT_RATE_UNIT_MS = 60_000;

    private final ListenerProfileJpaRepository profileRepository;
    private final ListenerLanguageJpaRepository languageRepository;
    private final ListenerIntentJpaRepository intentRepository;
    private final ListenerStyleJpaRepository styleRepository;
    private final ListenerTagJpaRepository tagRepository;
    private final VoiceAssetJpaRepository voiceRepository;
    private final RateConfigurationJpaRepository rateRepository;
    private final CatalogContract catalogContract;
    private final UserAccountContract userAccountContract;
    private final RoleAuthorizationContract roleAuthorizationContract;
    private final VoiceStoragePort voiceStoragePort;
    private final ObjectProvider<ProfileApplicationOwnershipPort> ownershipPortProvider;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public ListenerProfileService(
            ListenerProfileJpaRepository profileRepository,
            ListenerLanguageJpaRepository languageRepository,
            ListenerIntentJpaRepository intentRepository,
            ListenerStyleJpaRepository styleRepository,
            ListenerTagJpaRepository tagRepository,
            VoiceAssetJpaRepository voiceRepository,
            RateConfigurationJpaRepository rateRepository,
            CatalogContract catalogContract,
            UserAccountContract userAccountContract,
            RoleAuthorizationContract roleAuthorizationContract,
            VoiceStoragePort voiceStoragePort,
            ObjectProvider<ProfileApplicationOwnershipPort> ownershipPortProvider,
            EventOutbox outbox) {
        this.profileRepository = profileRepository;
        this.languageRepository = languageRepository;
        this.intentRepository = intentRepository;
        this.styleRepository = styleRepository;
        this.tagRepository = tagRepository;
        this.voiceRepository = voiceRepository;
        this.rateRepository = rateRepository;
        this.catalogContract = catalogContract;
        this.userAccountContract = userAccountContract;
        this.roleAuthorizationContract = roleAuthorizationContract;
        this.voiceStoragePort = voiceStoragePort;
        this.ownershipPortProvider = ownershipPortProvider;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public void upsertApplicantQualifications(
            UUID listenerId,
            UUID applicationId,
            String displayName,
            String bio,
            UUID avatarId,
            Collection<UUID> languageIds,
            Collection<DialectSelection> dialects,
            Collection<UUID> intentIds,
            Collection<UUID> styleIds,
            Collection<UUID> tagIds) {
        try {
            ListenerProfileRules.validateSafeText(displayName, 2, 80, "DISPLAY_NAME");
            if (bio != null && !bio.isBlank()) {
                ListenerProfileRules.validateSafeText(bio, 10, 500, "BIO");
            }
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Profile text violates platform safety or length rules.");
        }
        if (avatarId != null) {
            catalogContract.requireActiveAvatar(avatarId);
        }
        if (languageIds == null || languageIds.isEmpty()) {
            throw new ApiProblemException(422, "LANGUAGE_REQUIRED", "At least one language qualification is required.");
        }
        if (intentIds == null || intentIds.isEmpty()) {
            throw new ApiProblemException(422, "INTENT_REQUIRED", "At least one conversation intent is required.");
        }
        if (styleIds == null || styleIds.isEmpty()) {
            throw new ApiProblemException(422, "LISTENING_STYLE_REQUIRED", "At least one listening style is required.");
        }
        Set<UUID> uniqueLangs = new LinkedHashSet<>(languageIds);
        for (UUID langId : uniqueLangs) {
            catalogContract.requireActiveLanguage(langId);
        }
        List<DialectSelection> uniqueDialects = dialects == null ? List.of() : dialects.stream().distinct().toList();
        for (DialectSelection d : uniqueDialects) {
            if (!uniqueLangs.contains(d.languageId())) {
                throw new ApiProblemException(422, "DIALECT_LANGUAGE_NOT_SELECTED", "Dialect language must be selected.");
            }
            catalogContract.requireActiveDialectForLanguage(d.dialectId(), d.languageId());
        }
        Set<UUID> uniqueIntents = new LinkedHashSet<>(intentIds);
        for (UUID intentId : uniqueIntents) {
            catalogContract.requireActiveIntent(intentId);
        }
        Set<UUID> uniqueStyles = new LinkedHashSet<>(styleIds);
        for (UUID styleId : uniqueStyles) {
            catalogContract.requireActiveStyle(styleId);
        }
        Set<UUID> uniqueTags = tagIds == null ? Set.of() : new LinkedHashSet<>(tagIds);
        catalogContract.requireAllActiveTags(uniqueTags);

        languageRepository.deleteByListenerId(listenerId);
        languageRepository.flush();
        intentRepository.deleteByIdListenerId(listenerId);
        intentRepository.flush();
        styleRepository.deleteByIdListenerId(listenerId);
        styleRepository.flush();
        tagRepository.deleteByIdListenerId(listenerId);
        tagRepository.flush();

        Map<UUID, List<UUID>> dialectsByLang = uniqueDialects.stream()
                .collect(Collectors.groupingBy(DialectSelection::languageId,
                        Collectors.mapping(DialectSelection::dialectId, Collectors.toList())));
        for (UUID langId : uniqueLangs) {
            List<UUID> langDialects = dialectsByLang.getOrDefault(langId, List.of());
            if (langDialects.isEmpty()) {
                languageRepository.save(new ListenerLanguageEntity(
                        UUID.randomUUID(), listenerId, langId, null, ListenerLanguageEntity.STATUS_PENDING));
            } else {
                for (UUID dialectId : langDialects) {
                    languageRepository.save(new ListenerLanguageEntity(
                            UUID.randomUUID(), listenerId, langId, dialectId, ListenerLanguageEntity.STATUS_PENDING));
                }
            }
        }
        for (UUID intentId : uniqueIntents) {
            intentRepository.save(new ListenerIntentEntity(listenerId, intentId));
        }
        for (UUID styleId : uniqueStyles) {
            styleRepository.save(new ListenerStyleEntity(listenerId, styleId));
        }
        for (UUID tagId : uniqueTags) {
            tagRepository.save(new ListenerTagEntity(listenerId, tagId));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasRequiredQualifications(UUID listenerId) {
        return !languageRepository.findByListenerId(listenerId).isEmpty()
                && !intentRepository.findByIdListenerId(listenerId).isEmpty()
                && !styleRepository.findByIdListenerId(listenerId).isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCleanVoiceIntro(UUID applicationId) {
        return voiceRepository.findTopByApplicationIdOrderByCreatedAtDesc(applicationId)
                .map(v -> VoiceAssetEntity.SCAN_CLEAN.equals(v.getScanStatus())
                        && !VoiceAssetEntity.REVIEW_REJECTED.equals(v.getReviewStatus()))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasApprovedVoiceIntro(UUID applicationId) {
        return voiceRepository.findTopByApplicationIdOrderByCreatedAtDesc(applicationId)
                .map(v -> VoiceAssetEntity.SCAN_CLEAN.equals(v.getScanStatus())
                        && VoiceAssetEntity.REVIEW_APPROVED.equals(v.getReviewStatus()))
                .orElse(false);
    }

    @Transactional
    public ListenerProfileViews.VoiceUploadAuthView authorizeVoiceUpload(UUID userId, UUID applicationId, String mime) {
        requireEligibleUser(userId);
        requireApplicationOwnership(userId, applicationId);
        try {
            ListenerProfileRules.validateVoiceMetadata(mime, 1024L, 15);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Voice upload metadata is invalid.");
        }
        VoiceStoragePort.UploadAuthorization auth = voiceStoragePort.authorizeUpload(
                userId, applicationId, mime.trim().toLowerCase(), ListenerProfileRules.MAX_VOICE_BYTES);
        return new ListenerProfileViews.VoiceUploadAuthView(
                applicationId, auth.objectKey(), auth.uploadUrl(), auth.expiresAt(),
                ListenerProfileRules.MAX_VOICE_BYTES, ListenerProfileRules.MAX_VOICE_DURATION_SECONDS);
    }

    @Transactional
    public ListenerProfileViews.VoiceAssetView registerVoiceAsset(
            UUID userId,
            UUID applicationId,
            String objectKey,
            String mime,
            long bytes,
            int durationSeconds,
            String checksum) {
        requireEligibleUser(userId);
        requireApplicationOwnership(userId, applicationId);
        try {
            ListenerProfileRules.validateVoiceMetadata(mime, bytes, durationSeconds);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Voice introduction violates format or size limits.");
        }
        if (objectKey == null || !objectKey.startsWith("quarantine/voice-intros/" + userId + "/" + applicationId + "/")) {
            throw new ApiProblemException(422, "INVALID_VOICE_OBJECT_KEY", "Object key is not scoped to this application.");
        }
        VoiceStoragePort.ScanOutcome outcome = voiceStoragePort.scanQuarantinedObject(objectKey, mime, bytes, checksum);
        String scanStatus = switch (outcome) {
            case CLEAN -> VoiceAssetEntity.SCAN_CLEAN;
            case QUARANTINED -> VoiceAssetEntity.SCAN_QUARANTINED;
            case REJECTED -> VoiceAssetEntity.SCAN_REJECTED;
        };
        Instant now = clock.instant();
        VoiceAssetEntity saved = voiceRepository.save(new VoiceAssetEntity(
                UUID.randomUUID(),
                userId,
                applicationId,
                objectKey,
                mime.trim().toLowerCase(),
                bytes,
                durationSeconds,
                checksum,
                scanStatus,
                now));
        return toVoiceView(saved);
    }

    @Transactional
    public ListenerProfileViews.VoiceAssetView moderateVoiceAsset(
            UUID reviewerId,
            UUID applicationId,
            UUID assetId,
            boolean approved,
            String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Moderation decision reason is required.");
        }
        VoiceAssetEntity asset = voiceRepository.findByIdAndApplicationId(assetId, applicationId)
                .orElseThrow(() -> new ApiProblemException(404, "VOICE_ASSET_NOT_FOUND", "Voice asset not found."));
        if (approved && !VoiceAssetEntity.SCAN_CLEAN.equals(asset.getScanStatus())) {
            throw new ApiProblemException(422, "VOICE_NOT_CLEAN", "Quarantined or rejected voice assets cannot be approved.");
        }
        Instant now = clock.instant();
        asset.setReviewStatus(approved ? VoiceAssetEntity.REVIEW_APPROVED : VoiceAssetEntity.REVIEW_REJECTED);
        asset.setModerationReason(reason.trim());
        asset.setUpdatedAt(now);
        voiceRepository.save(asset);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "voice_asset",
                asset.getId(),
                approved ? "listener.voice_approved" : "listener.voice_rejected",
                "{\"reviewerId\":\"" + reviewerId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
        return toVoiceView(asset);
    }

    @Override
    @Transactional
    public void activateApprovedListener(
            UUID reviewerId,
            UUID listenerId,
            UUID applicationId,
            String displayName,
            String bio,
            UUID avatarId,
            long initialRatePaisePerMinute,
            String ratePolicyVersion,
            String reason) {
        try {
            ListenerProfileRules.validateRate(initialRatePaisePerMinute, DEFAULT_RATE_UNIT_MS);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Initial listener rate is invalid.");
        }
        CatalogViews.AvatarView avatar = catalogContract.requireActiveAvatar(avatarId);
        Instant now = clock.instant();

        for (ListenerLanguageEntity lang : languageRepository.findByListenerId(listenerId)) {
            lang.setQualificationStatus(ListenerLanguageEntity.STATUS_APPROVED);
            languageRepository.save(lang);
        }

        ListenerProfileEntity profile = profileRepository.findById(listenerId)
                .map(existing -> {
                    existing.setApprovedApplicationId(applicationId);
                    existing.setDisplayName(displayName);
                    existing.setBio(bio);
                    existing.setAvatarCatalogId(avatar.id());
                    existing.setStatus(ListenerProfileStatus.ACTIVE);
                    existing.setUpdatedAt(now);
                    return existing;
                })
                .orElseGet(() -> new ListenerProfileEntity(
                        listenerId, applicationId, displayName, bio, avatar.id(), ListenerProfileStatus.ACTIVE, now));
        profileRepository.save(profile);

        if (rateRepository.findByListenerIdOrderByEffectiveFromDesc(listenerId).isEmpty()) {
            rateRepository.save(new RateConfigurationEntity(
                    UUID.randomUUID(),
                    listenerId,
                    ratePolicyVersion,
                    now,
                    null,
                    initialRatePaisePerMinute,
                    DEFAULT_RATE_UNIT_MS,
                    "INR",
                    reviewerId,
                    reason,
                    now));
        }
    }

    @Override
    @Transactional
    public void suspendListener(UUID actorId, UUID listenerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Suspension reason is required.");
        }
        ListenerProfileEntity profile = profileRepository.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_PROFILE_NOT_FOUND", "Listener profile not found."));
        Instant now = clock.instant();
        profile.setStatus(ListenerProfileStatus.SUSPENDED);
        profile.setUpdatedAt(now);
        profileRepository.save(profile);
        roleAuthorizationContract.revokeListenerRoleOnSuspension(actorId, listenerId, reason);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_profile",
                listenerId,
                "listener.profile_suspended",
                "{\"actorId\":\"" + actorId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
    }

    @Transactional
    public void reactivateListener(UUID actorId, UUID listenerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Reactivation reason is required.");
        }
        ListenerProfileEntity profile = profileRepository.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_PROFILE_NOT_FOUND", "Listener profile not found."));
        Instant now = clock.instant();
        profile.setStatus(ListenerProfileStatus.ACTIVE);
        profile.setUpdatedAt(now);
        profileRepository.save(profile);
        roleAuthorizationContract.grantListenerRoleOnApproval(actorId, listenerId, profile.getApprovedApplicationId());
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_profile",
                listenerId,
                "listener.profile_reactivated",
                "{\"actorId\":\"" + actorId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
    }

    @Transactional
    public ListenerProfileViews.RateConfigurationView configureFutureRate(
            UUID actorId,
            UUID listenerId,
            long paisePerMinute,
            Instant effectiveFrom,
            String policyVersion,
            String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Rate configuration reason is required.");
        }
        profileRepository.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_PROFILE_NOT_FOUND", "Listener profile not found."));
        try {
            ListenerProfileRules.validateRate(paisePerMinute, DEFAULT_RATE_UNIT_MS);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Invalid listener rate.");
        }
        Instant now = clock.instant();
        if (effectiveFrom == null || effectiveFrom.isBefore(now)) {
            throw new ApiProblemException(422, "RETROACTIVE_RATE_FORBIDDEN", "Rate configurations must be effective now or in the future.");
        }
        rateRepository.findTopByListenerIdAndEffectiveToIsNullOrderByEffectiveFromDesc(listenerId)
                .ifPresent(current -> {
                    if (!effectiveFrom.isAfter(current.getEffectiveFrom())) {
                        throw new ApiProblemException(409, "RATE_WINDOW_OVERLAP", "New rate effectiveFrom must be after current rate start.");
                    }
                    current.setEffectiveTo(effectiveFrom);
                    rateRepository.save(current);
                });
        RateConfigurationEntity created = rateRepository.save(new RateConfigurationEntity(
                UUID.randomUUID(),
                listenerId,
                policyVersion,
                effectiveFrom,
                null,
                paisePerMinute,
                DEFAULT_RATE_UNIT_MS,
                "INR",
                actorId,
                reason.trim(),
                now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_rate",
                listenerId,
                "listener.rate_configured",
                "{\"paisePerUnit\":" + paisePerMinute + "}",
                now));
        return toRateView(created);
    }

    @Transactional(readOnly = true)
    public List<ListenerProfileViews.RateConfigurationView> listRates(UUID listenerId) {
        return rateRepository.findByListenerIdOrderByEffectiveFromDesc(listenerId).stream()
                .map(this::toRateView)
                .toList();
    }

    @Transactional(readOnly = true)
    public ListenerProfileSnapshot getOwnProfile(UUID listenerId) {
        return findPublicProfile(listenerId, clock.instant())
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_PROFILE_NOT_FOUND", "Listener profile not found."));
    }

    @Transactional
    public ListenerProfileSnapshot updateOwnProfile(UUID listenerId, String displayName, String bio) {
        ListenerProfileEntity profile = profileRepository.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_PROFILE_NOT_FOUND", "Listener profile not found."));
        if (profile.getStatus() == ListenerProfileStatus.SUSPENDED) {
            throw new ApiProblemException(403, "LISTENER_SUSPENDED", "Suspended listener profile cannot be edited.");
        }
        try {
            if (displayName != null) {
                profile.setDisplayName(ListenerProfileRules.validateSafeText(displayName, 2, 80, "DISPLAY_NAME"));
            }
            if (bio != null) {
                profile.setBio(ListenerProfileRules.validateSafeText(bio, 10, 500, "BIO"));
            }
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Profile update violates safety rules.");
        }
        profile.setUpdatedAt(clock.instant());
        profileRepository.save(profile);
        return buildSnapshot(profile, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ListenerProfileSnapshot> findPublicProfile(UUID listenerId, Instant at) {
        return profileRepository.findById(listenerId).map(p -> buildSnapshot(p, at));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ListenerProfileSnapshot> listActiveProfiles(Instant at) {
        return profileRepository.findByStatus(ListenerProfileStatus.ACTIVE).stream()
                .map(p -> buildSnapshot(p, at))
                .toList();
    }

    private ListenerProfileSnapshot buildSnapshot(ListenerProfileEntity p, Instant at) {
        UUID listenerId = p.getUserId();
        List<ListenerLanguageEntity> langs = languageRepository.findByListenerId(listenerId);
        Set<UUID> languageIds = langs.stream().map(ListenerLanguageEntity::getLanguageId).collect(Collectors.toUnmodifiableSet());
        Map<UUID, Set<UUID>> dialectsByLang = langs.stream()
                .filter(l -> l.getDialectId() != null)
                .collect(Collectors.groupingBy(
                        ListenerLanguageEntity::getLanguageId,
                        Collectors.mapping(ListenerLanguageEntity::getDialectId, Collectors.toUnmodifiableSet())));
        Set<UUID> intentIds = intentRepository.findByIdListenerId(listenerId).stream()
                .map(i -> i.getId().intentId())
                .collect(Collectors.toUnmodifiableSet());
        Set<UUID> styleIds = styleRepository.findByIdListenerId(listenerId).stream()
                .map(s -> s.getId().styleId())
                .collect(Collectors.toUnmodifiableSet());
        Set<UUID> tagIds = tagRepository.findByIdListenerId(listenerId).stream()
                .map(t -> t.getId().tagId())
                .collect(Collectors.toUnmodifiableSet());
        String voiceObjectKey = voiceRepository
                .findTopByUserIdAndReviewStatusOrderByCreatedAtDesc(listenerId, VoiceAssetEntity.REVIEW_APPROVED)
                .map(VoiceAssetEntity::getObjectKey)
                .orElse(null);
        RateConfigurationEntity rate = rateRepository.findEffectiveAt(listenerId, at).stream().findFirst().orElse(null);
        String avatarAssetKey = catalogContract.requireActiveAvatar(p.getAvatarCatalogId()).assetKey();
        return new ListenerProfileSnapshot(
                listenerId,
                p.getDisplayName(),
                p.getBio(),
                p.getAvatarCatalogId(),
                avatarAssetKey,
                p.getStatus(),
                languageIds,
                dialectsByLang,
                intentIds,
                styleIds,
                tagIds,
                voiceObjectKey,
                rate == null ? 0L : rate.getPaisePerUnit(),
                rate == null ? DEFAULT_RATE_UNIT_MS : rate.getUnitMs(),
                rate == null ? "INR" : rate.getCurrency(),
                rate == null ? "1.0" : rate.getPolicyVersion(),
                true,
                true,
                p.getQualityProjection(),
                p.getReliabilityProjection()
        );
    }

    private void requireEligibleUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active.");
        }
    }

    private void requireApplicationOwnership(UUID userId, UUID applicationId) {
        ProfileApplicationOwnershipPort port = ownershipPortProvider.getIfAvailable();
        if (port != null) {
            port.requireOwnedApplication(userId, applicationId);
        }
    }

    private static ListenerProfileViews.VoiceAssetView toVoiceView(VoiceAssetEntity v) {
        return new ListenerProfileViews.VoiceAssetView(
                v.getId(), v.getApplicationId(), v.getObjectKey(), v.getMime(),
                v.getBytes(), v.getDurationSeconds(), v.getScanStatus(),
                v.getReviewStatus(), v.getModerationReason(), v.getUpdatedAt());
    }

    private ListenerProfileViews.RateConfigurationView toRateView(RateConfigurationEntity r) {
        return new ListenerProfileViews.RateConfigurationView(
                r.getId(), r.getListenerId(), r.getPolicyVersion(), r.getEffectiveFrom(),
                r.getEffectiveTo(), r.getPaisePerUnit(), r.getUnitMs(), r.getCurrency(), r.getReason());
    }

    private static String sanitize(String value) {
        return value == null ? "" : value.replace("\"", "'").trim();
    }
}
