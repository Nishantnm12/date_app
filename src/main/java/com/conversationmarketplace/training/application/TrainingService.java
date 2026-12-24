package com.conversationmarketplace.training.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.training.contracts.TrainingApplicationOwnershipPort;
import com.conversationmarketplace.training.contracts.TrainingContract;
import com.conversationmarketplace.training.domain.TrainingScoringRules;
import com.conversationmarketplace.training.infrastructure.*;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TrainingService implements TrainingContract {
    private final TrainingModuleJpaRepository moduleRepository;
    private final TrainingCompletionJpaRepository completionRepository;
    private final AssessmentJpaRepository assessmentRepository;
    private final AssessmentQuestionJpaRepository questionRepository;
    private final AssessmentOptionJpaRepository optionRepository;
    private final AssessmentAttemptJpaRepository attemptRepository;
    private final AssessmentAnswerJpaRepository answerRepository;
    private final UserAccountContract userAccountContract;
    private final ObjectProvider<TrainingApplicationOwnershipPort> ownershipPortProvider;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public TrainingService(
            TrainingModuleJpaRepository moduleRepository,
            TrainingCompletionJpaRepository completionRepository,
            AssessmentJpaRepository assessmentRepository,
            AssessmentQuestionJpaRepository questionRepository,
            AssessmentOptionJpaRepository optionRepository,
            AssessmentAttemptJpaRepository attemptRepository,
            AssessmentAnswerJpaRepository answerRepository,
            UserAccountContract userAccountContract,
            ObjectProvider<TrainingApplicationOwnershipPort> ownershipPortProvider,
            EventOutbox outbox) {
        this.moduleRepository = moduleRepository;
        this.completionRepository = completionRepository;
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.optionRepository = optionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.userAccountContract = userAccountContract;
        this.ownershipPortProvider = ownershipPortProvider;
        this.outbox = outbox;
    }

    public record AnswerSubmission(UUID questionId, UUID selectedOptionId) {
    }

    public record QuestionCreation(String scenarioPrompt, List<OptionCreation> options) {
    }

    public record OptionCreation(String optionText, boolean correct) {
    }

    @Transactional(readOnly = true)
    public List<TrainingViews.TrainingModuleView> listModulesForApplication(UUID userId, UUID applicationId) {
        requireApplicationOwnership(userId, applicationId);
        List<TrainingModuleEntity> modules = moduleRepository.findByActiveTrueOrderByCodeAscVersionAsc();
        Map<UUID, TrainingCompletionEntity> completionsByModule = completionRepository.findByApplicationId(applicationId)
                .stream()
                .collect(Collectors.toMap(TrainingCompletionEntity::getModuleId, Function.identity()));
        List<AssessmentAttemptEntity> allAttempts = attemptRepository.findByApplicationId(applicationId);

        return modules.stream().map(module -> {
            TrainingCompletionEntity completion = completionsByModule.get(module.getId());
            List<TrainingViews.AssessmentSummaryView> assessmentViews = assessmentRepository
                    .findByModuleIdAndActiveTrue(module.getId()).stream()
                    .map(a -> {
                        List<AssessmentAttemptEntity> attempts = allAttempts.stream()
                                .filter(at -> at.getAssessmentId().equals(a.getId()))
                                .toList();
                        boolean passed = attempts.stream()
                                .anyMatch(at -> AssessmentAttemptEntity.STATUS_PASSED.equals(at.getStatus()));
                        return new TrainingViews.AssessmentSummaryView(
                                a.getId(), a.getVersion(), a.getPassScorePercent(),
                                a.getMaxAttempts(), a.getPassPolicyVersion(), passed, attempts.size());
                    })
                    .toList();
            return new TrainingViews.TrainingModuleView(
                    module.getId(),
                    module.getCode(),
                    module.getVersion(),
                    module.getTitle(),
                    module.getContentMarkdown(),
                    completion != null,
                    completion == null ? null : completion.getCompletedAt(),
                    assessmentViews
            );
        }).toList();
    }

    @Transactional
    public TrainingViews.TrainingCompletionView completeModule(UUID userId, UUID applicationId, UUID moduleId) {
        requireActiveUser(userId);
        requireApplicationOwnership(userId, applicationId);
        TrainingModuleEntity module = moduleRepository.findById(moduleId)
                .filter(TrainingModuleEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(404, "TRAINING_MODULE_NOT_FOUND", "Active training module not found."));
        TrainingCompletionEntity completion = completionRepository.findByApplicationIdAndModuleId(applicationId, module.getId())
                .orElseGet(() -> completionRepository.save(new TrainingCompletionEntity(
                        UUID.randomUUID(), userId, applicationId, module.getId(), clock.instant())));
        return new TrainingViews.TrainingCompletionView(
                completion.getId(), completion.getApplicationId(), completion.getModuleId(), completion.getCompletedAt());
    }

    @Transactional
    public TrainingViews.AssessmentAttemptView startAssessmentAttempt(UUID userId, UUID applicationId, UUID assessmentId) {
        requireActiveUser(userId);
        requireApplicationOwnership(userId, applicationId);
        AssessmentEntity assessment = assessmentRepository.findById(assessmentId)
                .filter(AssessmentEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(404, "ASSESSMENT_NOT_FOUND", "Active assessment not found."));

        if (completionRepository.findByApplicationIdAndModuleId(applicationId, assessment.getModuleId()).isEmpty()) {
            throw new ApiProblemException(422, "TRAINING_MODULE_NOT_COMPLETED",
                    "You must complete the associated training module before attempting this assessment.");
        }

        List<AssessmentAttemptEntity> existingAttempts = attemptRepository
                .findByApplicationIdAndAssessmentIdOrderByAttemptNumberAsc(applicationId, assessmentId);
        Optional<AssessmentAttemptEntity> inProgress = existingAttempts.stream()
                .filter(a -> AssessmentAttemptEntity.STATUS_IN_PROGRESS.equals(a.getStatus()))
                .findFirst();
        if (inProgress.isPresent()) {
            return buildAttemptView(inProgress.get());
        }

        boolean alreadyPassed = existingAttempts.stream()
                .anyMatch(a -> AssessmentAttemptEntity.STATUS_PASSED.equals(a.getStatus()));
        if (alreadyPassed) {
            throw new ApiProblemException(409, "ASSESSMENT_ALREADY_PASSED", "Assessment has already been passed.");
        }
        if (!TrainingScoringRules.canStartNewAttempt(existingAttempts.size(), assessment.getMaxAttempts(), false)) {
            throw new ApiProblemException(422, "ASSESSMENT_MAX_ATTEMPTS_EXCEEDED", "Maximum assessment attempts exceeded.");
        }

        AssessmentAttemptEntity created = attemptRepository.save(new AssessmentAttemptEntity(
                UUID.randomUUID(),
                userId,
                applicationId,
                assessmentId,
                existingAttempts.size() + 1,
                clock.instant()));
        return buildAttemptView(created);
    }

    @Transactional(readOnly = true)
    public TrainingViews.AssessmentAttemptView getAttempt(UUID userId, UUID attemptId) {
        AssessmentAttemptEntity attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "ASSESSMENT_ATTEMPT_NOT_FOUND", "Assessment attempt not found."));
        return buildAttemptView(attempt);
    }

    @Transactional
    public TrainingViews.AssessmentAttemptView submitAttempt(
            UUID userId,
            UUID attemptId,
            List<AnswerSubmission> answers) {
        AssessmentAttemptEntity attempt = attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "ASSESSMENT_ATTEMPT_NOT_FOUND", "Assessment attempt not found."));
        if (!AssessmentAttemptEntity.STATUS_IN_PROGRESS.equals(attempt.getStatus())) {
            throw new ApiProblemException(409, "ASSESSMENT_ALREADY_SUBMITTED", "Assessment attempt was already submitted.");
        }
        AssessmentEntity assessment = assessmentRepository.findById(attempt.getAssessmentId())
                .orElseThrow(() -> new IllegalStateException("Missing assessment"));
        List<AssessmentQuestionEntity> questions = questionRepository
                .findByAssessmentIdOrderByQuestionOrderAsc(assessment.getId());
        if (questions.isEmpty()) {
            throw new IllegalStateException("Assessment has no questions");
        }

        Map<UUID, UUID> answerByQuestion = new HashMap<>();
        for (AnswerSubmission sub : answers) {
            if (answerByQuestion.put(sub.questionId(), sub.selectedOptionId()) != null) {
                throw new ApiProblemException(400, "DUPLICATE_QUESTION_ANSWER", "Duplicate answer for question.");
            }
        }
        if (answerByQuestion.size() != questions.size()) {
            throw new ApiProblemException(422, "INCOMPLETE_ASSESSMENT", "All scenario questions must be answered.");
        }

        List<UUID> questionIds = questions.stream().map(AssessmentQuestionEntity::getId).toList();
        Map<UUID, AssessmentOptionEntity> optionsById = optionRepository
                .findByQuestionIdInOrderByOptionOrderAsc(questionIds).stream()
                .collect(Collectors.toMap(AssessmentOptionEntity::getId, Function.identity()));

        int correctCount = 0;
        for (AssessmentQuestionEntity q : questions) {
            UUID selectedOptId = answerByQuestion.get(q.getId());
            if (selectedOptId == null) {
                throw new ApiProblemException(422, "INCOMPLETE_ASSESSMENT", "All scenario questions must be answered.");
            }
            AssessmentOptionEntity selectedOpt = optionsById.get(selectedOptId);
            if (selectedOpt == null || !selectedOpt.getQuestionId().equals(q.getId())) {
                throw new ApiProblemException(422, "INVALID_OPTION_FOR_QUESTION", "Selected option does not belong to the question.");
            }
            answerRepository.save(new AssessmentAnswerEntity(attempt.getId(), q.getId(), selectedOpt.getId()));
            if (selectedOpt.isCorrect()) {
                correctCount++;
            }
        }

        int scorePercent = TrainingScoringRules.computeScorePercent(questions.size(), correctCount);
        boolean passed = TrainingScoringRules.isPassing(scorePercent, assessment.getPassScorePercent());
        Instant now = clock.instant();
        attempt.setScorePercent(scorePercent);
        attempt.setStatus(passed ? AssessmentAttemptEntity.STATUS_PASSED : AssessmentAttemptEntity.STATUS_FAILED);
        attempt.setSubmittedAt(now);
        attemptRepository.save(attempt);

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "assessment_attempt",
                attempt.getId(),
                passed ? "training.assessment_passed" : "training.assessment_failed",
                "{\"scorePercent\":" + scorePercent + "}",
                now));
        return buildAttemptView(attempt);
    }

    @Transactional
    public TrainingViews.TrainingModuleView createModule(
            UUID actorId,
            String code,
            String version,
            String title,
            String contentMarkdown,
            String reason) {
        if (moduleRepository.findByCodeAndVersion(code, version).isPresent()) {
            throw new ApiProblemException(409, "TRAINING_VERSION_EXISTS", "Training module version already exists.");
        }
        Instant now = clock.instant();
        TrainingModuleEntity saved = moduleRepository.save(new TrainingModuleEntity(
                UUID.randomUUID(), code.trim(), version.trim(), title.trim(), contentMarkdown, true, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "training_module",
                saved.getId(),
                "training.module_created",
                "{\"actorId\":\"" + actorId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
        return new TrainingViews.TrainingModuleView(
                saved.getId(), saved.getCode(), saved.getVersion(), saved.getTitle(),
                saved.getContentMarkdown(), false, null, List.of());
    }

    @Transactional
    public TrainingViews.TrainingModuleView publishNewModuleVersion(
            UUID actorId,
            UUID existingModuleId,
            String version,
            String title,
            String contentMarkdown,
            boolean deactivatePriorVersions,
            String reason) {
        TrainingModuleEntity existing = moduleRepository.findById(existingModuleId)
                .orElseThrow(() -> new ApiProblemException(404, "TRAINING_MODULE_NOT_FOUND", "Training module not found."));
        if (moduleRepository.findByCodeAndVersion(existing.getCode(), version).isPresent()) {
            throw new ApiProblemException(409, "TRAINING_VERSION_EXISTS", "Training module version already exists.");
        }
        if (deactivatePriorVersions) {
            for (TrainingModuleEntity active : moduleRepository.findByCodeAndActiveTrue(existing.getCode())) {
                active.setActive(false);
                moduleRepository.save(active);
            }
        }
        Instant now = clock.instant();
        TrainingModuleEntity saved = moduleRepository.save(new TrainingModuleEntity(
                UUID.randomUUID(), existing.getCode(), version.trim(), title.trim(), contentMarkdown, true, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "training_module",
                saved.getId(),
                "training.module_version_published",
                "{\"actorId\":\"" + actorId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
        return new TrainingViews.TrainingModuleView(
                saved.getId(), saved.getCode(), saved.getVersion(), saved.getTitle(),
                saved.getContentMarkdown(), false, null, List.of());
    }

    @Transactional
    public TrainingViews.AssessmentSummaryView createAssessment(
            UUID actorId,
            UUID moduleId,
            String version,
            int passScorePercent,
            int maxAttempts,
            String passPolicyVersion,
            List<QuestionCreation> questions,
            String reason) {
        TrainingModuleEntity module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ApiProblemException(404, "TRAINING_MODULE_NOT_FOUND", "Training module not found."));
        if (questions == null || questions.isEmpty()) {
            throw new ApiProblemException(422, "ASSESSMENT_QUESTIONS_REQUIRED", "At least one scenario question is required.");
        }
        Instant now = clock.instant();
        AssessmentEntity assessment = assessmentRepository.save(new AssessmentEntity(
                UUID.randomUUID(), module.getId(), version.trim(), passScorePercent,
                maxAttempts, passPolicyVersion.trim(), true, now));
        int qOrder = 1;
        for (QuestionCreation q : questions) {
            if (q.options() == null || q.options().size() < 2
                    || q.options().stream().filter(OptionCreation::correct).count() != 1) {
                throw new ApiProblemException(422, "INVALID_QUESTION_OPTIONS",
                        "Each question requires at least two options and exactly one correct option.");
            }
            AssessmentQuestionEntity qEntity = questionRepository.save(new AssessmentQuestionEntity(
                    UUID.randomUUID(), assessment.getId(), qOrder++, q.scenarioPrompt()));
            int oOrder = 1;
            for (OptionCreation o : q.options()) {
                optionRepository.save(new AssessmentOptionEntity(
                        UUID.randomUUID(), qEntity.getId(), oOrder++, o.optionText(), o.correct()));
            }
        }
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "assessment",
                assessment.getId(),
                "training.assessment_created",
                "{\"actorId\":\"" + actorId + "\",\"reason\":\"" + sanitize(reason) + "\"}",
                now));
        return new TrainingViews.AssessmentSummaryView(
                assessment.getId(), assessment.getVersion(), assessment.getPassScorePercent(),
                assessment.getMaxAttempts(), assessment.getPassPolicyVersion(), false, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCompletedAllRequiredTrainingAndAssessments(UUID applicationId) {
        List<TrainingModuleEntity> requiredModules = moduleRepository.findByActiveTrueOrderByCodeAscVersionAsc();
        if (requiredModules.isEmpty()) {
            return false;
        }
        Set<UUID> completedModuleIds = completionRepository.findByApplicationId(applicationId).stream()
                .map(TrainingCompletionEntity::getModuleId)
                .collect(Collectors.toSet());
        for (TrainingModuleEntity m : requiredModules) {
            if (!completedModuleIds.contains(m.getId())) {
                return false;
            }
        }
        List<AssessmentEntity> requiredAssessments = assessmentRepository.findByActiveTrue().stream()
                .filter(a -> requiredModules.stream().anyMatch(m -> m.getId().equals(a.getModuleId())))
                .toList();
        Set<UUID> passedAssessmentIds = attemptRepository.findByApplicationId(applicationId).stream()
                .filter(at -> AssessmentAttemptEntity.STATUS_PASSED.equals(at.getStatus()))
                .map(AssessmentAttemptEntity::getAssessmentId)
                .collect(Collectors.toSet());
        for (AssessmentEntity a : requiredAssessments) {
            if (!passedAssessmentIds.contains(a.getId())) {
                return false;
            }
        }
        return true;
    }

    private TrainingViews.AssessmentAttemptView buildAttemptView(AssessmentAttemptEntity attempt) {
        List<AssessmentQuestionEntity> questions = questionRepository
                .findByAssessmentIdOrderByQuestionOrderAsc(attempt.getAssessmentId());
        List<UUID> qIds = questions.stream().map(AssessmentQuestionEntity::getId).toList();
        Map<UUID, List<TrainingViews.OptionView>> optionsByQuestion = qIds.isEmpty()
                ? Map.of()
                : optionRepository.findByQuestionIdInOrderByOptionOrderAsc(qIds).stream()
                .collect(Collectors.groupingBy(
                        AssessmentOptionEntity::getQuestionId,
                        Collectors.mapping(o -> new TrainingViews.OptionView(o.getId(), o.getOptionOrder(), o.getOptionText()), Collectors.toList())));
        List<TrainingViews.QuestionView> questionViews = questions.stream()
                .map(q -> new TrainingViews.QuestionView(
                        q.getId(), q.getQuestionOrder(), q.getScenarioPrompt(),
                        optionsByQuestion.getOrDefault(q.getId(), List.of())))
                .toList();
        return new TrainingViews.AssessmentAttemptView(
                attempt.getId(),
                attempt.getApplicationId(),
                attempt.getAssessmentId(),
                attempt.getAttemptNumber(),
                attempt.getStatus(),
                attempt.getScorePercent(),
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                questionViews
        );
    }

    private void requireActiveUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active before completing training.");
        }
    }

    private void requireApplicationOwnership(UUID userId, UUID applicationId) {
        TrainingApplicationOwnershipPort port = ownershipPortProvider.getIfAvailable();
        if (port != null) {
            port.requireOwnedApplication(userId, applicationId);
        }
    }

    private static String sanitize(String value) {
        return value == null ? "" : value.replace("\"", "'").trim();
    }
}
