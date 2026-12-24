package com.conversationmarketplace.applications.api;

import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.applications.contracts.ApplicationViews;
import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileContract;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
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
public class ListenerApplicationController {
    private final ListenerApplicationService applicationService;
    private final SecurityPrincipalAccessor principalAccessor;

    public ListenerApplicationController(
            ListenerApplicationService applicationService,
            SecurityPrincipalAccessor principalAccessor) {
        this.applicationService = applicationService;
        this.principalAccessor = principalAccessor;
    }

    public record DialectRequest(@NotNull UUID languageId, @NotNull UUID dialectId) {
    }

    public record UpsertApplicationRequest(
            @Min(1) int declaredAge,
            @NotBlank String displayName,
            String bio,
            @NotNull UUID avatarId,
            @NotBlank String availabilitySummary,
            @NotEmpty List<@NotNull UUID> languageIds,
            @Valid List<DialectRequest> dialects,
            @NotEmpty List<@NotNull UUID> intentIds,
            @NotEmpty List<@NotNull UUID> styleIds,
            List<@NotNull UUID> tagIds
    ) {
    }

    public record ApplicationDecisionRequest(
            @NotNull Boolean approved,
            @Min(0) long initialRatePaisePerMinute,
            @NotBlank String reason
    ) {
    }

    @PostMapping("/listener-applications")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationViews.ListenerApplicationView create(@RequestBody @Valid UpsertApplicationRequest request) {
        AuthenticatedPrincipal principal = requireEligiblePrincipal();
        return applicationService.createOrGetOpenApplication(
                principal.userId(),
                request.declaredAge(),
                request.displayName(),
                request.bio(),
                request.avatarId(),
                request.availabilitySummary(),
                request.languageIds(),
                mapDialects(request.dialects()),
                request.intentIds(),
                request.styleIds(),
                request.tagIds());
    }

    @GetMapping("/me/listener-applications")
    public List<ApplicationViews.ListenerApplicationView> listMine() {
        return applicationService.listMine(requireEligiblePrincipal().userId());
    }

    @GetMapping("/me/listener-applications/{id}")
    public ApplicationViews.ListenerApplicationView getMine(@PathVariable UUID id) {
        return applicationService.getMine(requireEligiblePrincipal().userId(), id);
    }

    @PatchMapping("/me/listener-applications/{id}")
    public ApplicationViews.ListenerApplicationView updateDraft(
            @PathVariable UUID id,
            @RequestBody @Valid UpsertApplicationRequest request) {
        return applicationService.updateDraft(
                requireEligiblePrincipal().userId(),
                id,
                request.declaredAge(),
                request.displayName(),
                request.bio(),
                request.avatarId(),
                request.availabilitySummary(),
                request.languageIds(),
                mapDialects(request.dialects()),
                request.intentIds(),
                request.styleIds(),
                request.tagIds());
    }

    @PostMapping("/me/listener-applications/{id}/submission")
    public ApplicationViews.ListenerApplicationView submit(@PathVariable UUID id) {
        return applicationService.submit(requireEligiblePrincipal().userId(), id);
    }

    @GetMapping("/admin/listener-applications")
    @PreAuthorize("hasAuthority('listener.review')")
    public List<ApplicationViews.ListenerApplicationView> listAdmin(
            @RequestParam(required = false) ListenerApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireStaffMfa();
        return applicationService.listForAdmin(status, page, size);
    }

    @GetMapping("/admin/listener-applications/{id}")
    @PreAuthorize("hasAuthority('listener.review')")
    public ApplicationViews.ListenerApplicationView getAdmin(@PathVariable UUID id) {
        requireStaffMfa();
        return applicationService.getForAdmin(id);
    }

    @PostMapping("/admin/listener-applications/{id}/decisions")
    @PreAuthorize("hasAuthority('listener.review')")
    public ApplicationViews.ListenerApplicationView decide(
            @PathVariable UUID id,
            @RequestBody @Valid ApplicationDecisionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return applicationService.decide(
                actor.userId(),
                id,
                Boolean.TRUE.equals(request.approved()),
                request.initialRatePaisePerMinute(),
                request.reason());
    }

    private List<ListenerProfileContract.DialectSelection> mapDialects(List<DialectRequest> dialects) {
        if (dialects == null) {
            return List.of();
        }
        return dialects.stream()
                .map(d -> new ListenerProfileContract.DialectSelection(d.languageId(), d.dialectId()))
                .toList();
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
