package com.conversationmarketplace.applications.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.applications.contracts.ApplicationViews;
import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;
import com.conversationmarketplace.applications.domain.ApplicationLifecycleRules;
import com.conversationmarketplace.applications.infrastructure.ApplicationEventEntity;
import com.conversationmarketplace.applications.infrastructure.ApplicationEventJpaRepository;
import com.conversationmarketplace.applications.infrastructure.ListenerApplicationEntity;
import com.conversationmarketplace.applications.infrastructure.ListenerApplicationJpaRepository;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileContract;
import com.conversationmarketplace.listenerprofiles.contracts.ProfileApplicationOwnershipPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.training.contracts.TrainingApplicationOwnershipPort;
import com.conversationmarketplace.training.contracts.TrainingContract;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import com.conversationmarketplace.verification.contracts.ApplicationOwnershipPort;
import com.conversationmarketplace.verification.contracts.VerificationContract;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ListenerApplicationService
        implements ApplicationOwnershipPort, TrainingApplicationOwnershipPort, ProfileApplicationOwnershipPort {

    private static final Set<ListenerApplicationStatus> OPEN_STATUSES = Set.of(
            ListenerApplicationStatus.DRAFT,
            ListenerApplicationStatus.SUBMITTED,
            ListenerApplicationStatus.UNDER_REVIEW
    );

    private final ListenerApplicationJpaRepository applicationRepository;
    private final ApplicationEventJpaRepository eventRepository;
    private final UserAccountContract userAccountContract;
    private final VerificationContract verificationContract;
    private final TrainingContract trainingContract;
    private final ListenerProfileContract listenerProfileContract;
    private final RoleAuthorizationContract roleAuthorizationContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public ListenerApplicationService(
            ListenerApplicationJpaRepository applicationRepository,
            ApplicationEventJpaRepository eventRepository,
            UserAccountContract userAccountContract,
            VerificationContract verificationContract,
            TrainingContract trainingContract,
            ListenerProfileContract listenerProfileContract,
            RoleAuthorizationContract roleAuthorizationContract,
            EventOutbox outbox) {
        this.applicationRepository = applicationRepository;
        this.eventRepository = eventRepository;
        this.userAccountContract = userAccountContract;
        this.verificationContract = verificationContract;
        this.trainingContract = trainingContract;
        this.listenerProfileContract = listenerProfileContract;
        this.roleAuthorizationContract = roleAuthorizationContract;
        this.outbox = outbox;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireOwnedApplication(UUID userId, UUID applicationId) {
        applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
    }

    @Transactional
    public ApplicationViews.ListenerApplicationView createOrGetOpenApplication(
            UUID userId,
            int declaredAge,
            String displayName,
            String bio,
            UUID avatarId,
            String availabilitySummary,
            Collection<UUID> languageIds,
            Collection<ListenerProfileContract.DialectSelection> dialects,
            Collection<UUID> intentIds,
            Collection<UUID> styleIds,
            Collection<UUID> tagIds) {
        UserSnapshot user = requireEligibleUser(userId);
        if (!user.adultStatus().isAdultEligible()) {
            throw new ApiProblemException(422, "ADULT_ELIGIBILITY_REQUIRED", "Confirmed adulthood is required.");
        }
        try {
            ApplicationLifecycleRules.validateDeclaredAge(declaredAge);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Listener applicants must be at least 18 years old.");
        }
        var existingOpen = applicationRepository.findFirstByUserIdAndStatusIn(userId, OPEN_STATUSES);
        if (existingOpen.isPresent()) {
            return toView(existingOpen.get());
        }
        Instant now = clock.instant();
        UUID appId = UUID.randomUUID();
        listenerProfileContract.upsertApplicantQualifications(
                userId, appId, displayName, bio, avatarId,
                languageIds, dialects, intentIds, styleIds, tagIds);
        ListenerApplicationEntity saved = applicationRepository.save(new ListenerApplicationEntity(
                appId,
                userId,
                declaredAge,
                displayName.trim(),
                bio == null ? null : bio.trim(),
                avatarId,
                availabilitySummary.trim(),
                "1.0",
                now));
        eventRepository.save(new ApplicationEventEntity(
                UUID.randomUUID(), appId, null, ListenerApplicationStatus.DRAFT.name(),
                userId, "Application created", now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_application",
                appId,
                "listener.application_created",
                "{\"userId\":\"" + userId + "\"}",
                now));
        return toView(saved);
    }

    @Transactional(readOnly = true)
    public List<ApplicationViews.ListenerApplicationView> listMine(UUID userId) {
        return applicationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationViews.ListenerApplicationView getMine(UUID userId, UUID applicationId) {
        ListenerApplicationEntity app = applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
        return toView(app);
    }

    @Transactional
    public ApplicationViews.ListenerApplicationView updateDraft(
            UUID userId,
            UUID applicationId,
            int declaredAge,
            String displayName,
            String bio,
            UUID avatarId,
            String availabilitySummary,
            Collection<UUID> languageIds,
            Collection<ListenerProfileContract.DialectSelection> dialects,
            Collection<UUID> intentIds,
            Collection<UUID> styleIds,
            Collection<UUID> tagIds) {
        ListenerApplicationEntity app = applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
        if (!ApplicationLifecycleRules.canEdit(app.getStatus())) {
            throw new ApiProblemException(409, "APPLICATION_NOT_EDITABLE", "Only draft applications can be edited.");
        }
        try {
            ApplicationLifecycleRules.validateDeclaredAge(declaredAge);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Listener applicants must be at least 18 years old.");
        }
        listenerProfileContract.upsertApplicantQualifications(
                userId, applicationId, displayName, bio, avatarId,
                languageIds, dialects, intentIds, styleIds, tagIds);
        app.setDeclaredAge(declaredAge);
        app.setDisplayName(displayName.trim());
        app.setBio(bio == null ? null : bio.trim());
        app.setAvatarCatalogId(avatarId);
        app.setAvailabilitySummary(availabilitySummary.trim());
        app.setUpdatedAt(clock.instant());
        return toView(applicationRepository.save(app));
    }

    @Transactional
    public ApplicationViews.ListenerApplicationView submit(UUID userId, UUID applicationId) {
        requireEligibleUser(userId);
        ListenerApplicationEntity app = applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
        if (!ApplicationLifecycleRules.canSubmit(app.getStatus())) {
            throw new ApiProblemException(409, "APPLICATION_NOT_SUBMITTABLE", "Application cannot be submitted in its current state.");
        }
        Instant now = clock.instant();
        if (!verificationContract.isApplicationVerified(applicationId, now)) {
            throw new ApiProblemException(422, "KYC_VERIFICATION_REQUIRED", "Verified KYC and age check is required before submission.");
        }
        if (!trainingContract.hasCompletedAllRequiredTrainingAndAssessments(applicationId)) {
            throw new ApiProblemException(422, "TRAINING_PREREQUISITE_REQUIRED", "All required training modules and scenario assessments must be passed.");
        }
        if (!listenerProfileContract.hasRequiredQualifications(userId)) {
            throw new ApiProblemException(422, "QUALIFICATIONS_REQUIRED", "Languages, intents, and listening styles are required.");
        }
        if (!listenerProfileContract.hasCleanVoiceIntro(applicationId)) {
            throw new ApiProblemException(422, "VOICE_INTRO_REQUIRED", "A scanned clean voice introduction is required before submission.");
        }
        app.setStatus(ListenerApplicationStatus.SUBMITTED);
        app.setSubmittedAt(now);
        app.setUpdatedAt(now);
        applicationRepository.save(app);

        eventRepository.save(new ApplicationEventEntity(
                UUID.randomUUID(), applicationId, ListenerApplicationStatus.DRAFT.name(),
                ListenerApplicationStatus.SUBMITTED.name(), userId, "Applicant submitted", now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_application",
                applicationId,
                "listener.application_submitted",
                "{\"userId\":\"" + userId + "\"}",
                now));
        return toView(app);
    }

    @Transactional(readOnly = true)
    public List<ApplicationViews.ListenerApplicationView> listForAdmin(ListenerApplicationStatus statusOrNull, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var result = statusOrNull != null
                ? applicationRepository.findByStatus(statusOrNull, pageable)
                : applicationRepository.findAll(pageable);
        return result.stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationViews.ListenerApplicationView getForAdmin(UUID applicationId) {
        return applicationRepository.findById(applicationId)
                .map(this::toView)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
    }

    @Transactional
    public ApplicationViews.ListenerApplicationView decide(
            UUID reviewerId,
            UUID applicationId,
            boolean approved,
            long initialRatePaisePerMinute,
            String reason) {
        ListenerApplicationEntity app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ApiProblemException(404, "APPLICATION_NOT_FOUND", "Listener application not found."));
        try {
            ApplicationLifecycleRules.validateReviewerDecision(reviewerId, app.getUserId(), reason);
        } catch (IllegalArgumentException ex) {
            int status = "SELF_APPROVAL_FORBIDDEN".equals(ex.getMessage()) ? 403 : 400;
            throw new ApiProblemException(status, ex.getMessage(), "Invalid reviewer decision.");
        }
        if (!ApplicationLifecycleRules.canDecide(app.getStatus())) {
            throw new ApiProblemException(409, "APPLICATION_DECISION_CONFLICT", "Application is not awaiting review.");
        }
        Instant now = clock.instant();
        String fromState = app.getStatus().name();
        if (!approved) {
            app.setStatus(ListenerApplicationStatus.REJECTED);
            app.setReviewerId(reviewerId);
            app.setDecisionReason(reason.trim());
            app.setDecidedAt(now);
            app.setUpdatedAt(now);
            applicationRepository.save(app);
            eventRepository.save(new ApplicationEventEntity(
                    UUID.randomUUID(), applicationId, fromState, ListenerApplicationStatus.REJECTED.name(),
                    reviewerId, reason.trim(), now));
            outbox.append(new OutboxEvent(
                    UUID.randomUUID(),
                    "listener_application",
                    applicationId,
                    "listener.application_rejected",
                    "{\"reviewerId\":\"" + reviewerId + "\"}",
                    now));
            return toView(app);
        }

        // Revalidate ALL prerequisites at decision time (BR-001, FR-LIS-002..005).
        UserSnapshot applicant = requireEligibleUser(app.getUserId());
        if (!applicant.adultStatus().isAdultEligible() || app.getDeclaredAge() < 18) {
            throw new ApiProblemException(422, "ADULT_ELIGIBILITY_REQUIRED", "Applicant is not adult eligible.");
        }
        if (!verificationContract.isApplicationVerified(applicationId, now)) {
            throw new ApiProblemException(422, "KYC_VERIFICATION_REQUIRED", "Applicant KYC verification is missing or expired.");
        }
        if (!trainingContract.hasCompletedAllRequiredTrainingAndAssessments(applicationId)) {
            throw new ApiProblemException(422, "TRAINING_PREREQUISITE_REQUIRED", "Applicant training and assessments are incomplete.");
        }
        if (!listenerProfileContract.hasRequiredQualifications(app.getUserId())) {
            throw new ApiProblemException(422, "QUALIFICATIONS_REQUIRED", "Applicant qualifications are incomplete.");
        }
        if (!listenerProfileContract.hasApprovedVoiceIntro(applicationId)) {
            throw new ApiProblemException(422, "VOICE_APPROVAL_REQUIRED", "Voice introduction must be moderated and approved first.");
        }
        if (app.getAvatarCatalogId() == null) {
            throw new ApiProblemException(422, "AVATAR_REQUIRED", "An approved catalog avatar is required.");
        }

        app.setStatus(ListenerApplicationStatus.APPROVED);
        app.setReviewerId(reviewerId);
        app.setDecisionReason(reason.trim());
        app.setDecidedAt(now);
        app.setUpdatedAt(now);
        applicationRepository.save(app);

        listenerProfileContract.activateApprovedListener(
                reviewerId,
                app.getUserId(),
                app.getId(),
                app.getDisplayName(),
                app.getBio(),
                app.getAvatarCatalogId(),
                initialRatePaisePerMinute,
                "1.0",
                reason.trim());
        roleAuthorizationContract.grantListenerRoleOnApproval(reviewerId, app.getUserId(), app.getId());

        eventRepository.save(new ApplicationEventEntity(
                UUID.randomUUID(), applicationId, fromState, ListenerApplicationStatus.APPROVED.name(),
                reviewerId, reason.trim(), now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_application",
                applicationId,
                "listener.application_approved",
                "{\"reviewerId\":\"" + reviewerId + "\",\"listenerId\":\"" + app.getUserId() + "\"}",
                now));
        return toView(app);
    }

    private UserSnapshot requireEligibleUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active.");
        }
        return user;
    }

    private ApplicationViews.ListenerApplicationView toView(ListenerApplicationEntity a) {
        return new ApplicationViews.ListenerApplicationView(
                a.getId(),
                a.getUserId(),
                a.getStatus(),
                a.getDeclaredAge(),
                a.getDisplayName(),
                a.getBio(),
                a.getAvatarCatalogId(),
                a.getAvailabilitySummary(),
                a.getPolicyVersion(),
                a.getSubmittedAt(),
                a.getReviewerId(),
                a.getDecisionReason(),
                a.getDecidedAt(),
                a.getUpdatedAt()
        );
    }
}
