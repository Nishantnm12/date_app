package com.conversationmarketplace.training.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.training.application.TrainingService;
import com.conversationmarketplace.training.application.TrainingViews;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TrainingController {
    private final TrainingService trainingService;
    private final SecurityPrincipalAccessor principalAccessor;

    public TrainingController(TrainingService trainingService, SecurityPrincipalAccessor principalAccessor) {
        this.trainingService = trainingService;
        this.principalAccessor = principalAccessor;
    }

    public record CompleteModuleRequest(@NotNull UUID moduleId) {
    }

    public record StartAttemptRequest(@NotNull UUID assessmentId) {
    }

    public record AnswerItemRequest(@NotNull UUID questionId, @NotNull UUID selectedOptionId) {
    }

    public record SubmitAttemptRequest(@NotEmpty @Valid List<AnswerItemRequest> answers) {
    }

    public record CreateModuleRequest(
            @NotBlank String code,
            @NotBlank String version,
            @NotBlank String title,
            @NotBlank String contentMarkdown,
            @NotBlank String reason
    ) {
    }

    public record PublishModuleVersionRequest(
            @NotBlank String version,
            @NotBlank String title,
            @NotBlank String contentMarkdown,
            boolean deactivatePriorVersions,
            @NotBlank String reason
    ) {
    }

    public record OptionCreateRequest(@NotBlank String optionText, boolean correct) {
    }

    public record QuestionCreateRequest(@NotBlank String scenarioPrompt, @NotEmpty @Valid List<OptionCreateRequest> options) {
    }

    public record CreateAssessmentRequest(
            @NotNull UUID moduleId,
            @NotBlank String version,
            @Min(1) @Max(100) int passScorePercent,
            @Min(1) @Max(10) int maxAttempts,
            @NotBlank String passPolicyVersion,
            @NotEmpty @Valid List<QuestionCreateRequest> questions,
            @NotBlank String reason
    ) {
    }

    @GetMapping("/me/listener-applications/{id}/training-modules")
    public List<TrainingViews.TrainingModuleView> listModules(@PathVariable UUID id) {
        return trainingService.listModulesForApplication(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/me/listener-applications/{id}/training-completions")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingViews.TrainingCompletionView completeModule(
            @PathVariable UUID id,
            @RequestBody @Valid CompleteModuleRequest request) {
        return trainingService.completeModule(requireEligiblePrincipal().userId(), id, request.moduleId());
    }

    @PostMapping("/me/listener-applications/{id}/assessment-attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingViews.AssessmentAttemptView startAttempt(
            @PathVariable UUID id,
            @RequestBody @Valid StartAttemptRequest request) {
        return trainingService.startAssessmentAttempt(requireEligiblePrincipal().userId(), id, request.assessmentId());
    }

    @GetMapping("/me/assessment-attempts/{attemptId}")
    public TrainingViews.AssessmentAttemptView getAttempt(@PathVariable UUID attemptId) {
        return trainingService.getAttempt(requireEligiblePrincipal().userId(), attemptId);
    }

    @PostMapping("/me/assessment-attempts/{attemptId}/submission")
    public TrainingViews.AssessmentAttemptView submitAttempt(
            @PathVariable UUID attemptId,
            @RequestBody @Valid SubmitAttemptRequest request) {
        List<TrainingService.AnswerSubmission> answers = request.answers().stream()
                .map(a -> new TrainingService.AnswerSubmission(a.questionId(), a.selectedOptionId()))
                .toList();
        return trainingService.submitAttempt(requireEligiblePrincipal().userId(), attemptId, answers);
    }

    @PostMapping("/admin/training-modules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('training.manage')")
    public TrainingViews.TrainingModuleView createModule(@RequestBody @Valid CreateModuleRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return trainingService.createModule(
                actor.userId(), request.code(), request.version(), request.title(), request.contentMarkdown(), request.reason());
    }

    @PostMapping("/admin/training-modules/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('training.manage')")
    public TrainingViews.TrainingModuleView publishVersion(
            @PathVariable UUID id,
            @RequestBody @Valid PublishModuleVersionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return trainingService.publishNewModuleVersion(
                actor.userId(), id, request.version(), request.title(),
                request.contentMarkdown(), request.deactivatePriorVersions(), request.reason());
    }

    @PostMapping("/admin/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('training.manage')")
    public TrainingViews.AssessmentSummaryView createAssessment(@RequestBody @Valid CreateAssessmentRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        List<TrainingService.QuestionCreation> questions = request.questions().stream()
                .map(q -> new TrainingService.QuestionCreation(
                        q.scenarioPrompt(),
                        q.options().stream()
                                .map(o -> new TrainingService.OptionCreation(o.optionText(), o.correct()))
                                .toList()))
                .toList();
        return trainingService.createAssessment(
                actor.userId(), request.moduleId(), request.version(),
                request.passScorePercent(), request.maxAttempts(),
                request.passPolicyVersion(), questions, request.reason());
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
