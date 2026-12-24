package com.conversationmarketplace.reporting.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.reporting.application.ReportingService;
import com.conversationmarketplace.reporting.application.ReportingViews;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ReportingController {
    private final ReportingService reportingService;
    private final SecurityPrincipalAccessor principalAccessor;

    public ReportingController(ReportingService reportingService, SecurityPrincipalAccessor principalAccessor) {
        this.reportingService = reportingService;
        this.principalAccessor = principalAccessor;
    }

    public record CreateReportRequest(
            @NotNull UUID subjectUserId,
            UUID sessionId,
            @NotNull UUID categoryId,
            @NotBlank String description
    ) {
    }

    @GetMapping("/report-categories")
    public List<ReportingViews.ReportCategoryView> listCategories() {
        requireEligiblePrincipal();
        return reportingService.listCategories();
    }

    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportingViews.ReportView createReport(@RequestBody @Valid CreateReportRequest request) {
        AuthenticatedPrincipal principal = requireEligiblePrincipal();
        return reportingService.createReport(
                principal.userId(), request.subjectUserId(), request.sessionId(),
                request.categoryId(), request.description());
    }

    @GetMapping("/me/reports")
    public List<ReportingViews.ReportView> listMyReports() {
        return reportingService.listMyReports(requireEligiblePrincipal().userId());
    }

    @GetMapping("/me/reports/{id}")
    public ReportingViews.ReportView getMyReport(@PathVariable UUID id) {
        return reportingService.getMyReport(requireEligiblePrincipal().userId(), id);
    }

    @PutMapping("/me/blocks/{userId}")
    public ReportingViews.BlockView blockUser(@PathVariable UUID userId) {
        return reportingService.blockUser(requireEligiblePrincipal().userId(), userId);
    }

    @DeleteMapping("/me/blocks/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblockUser(@PathVariable UUID userId) {
        reportingService.unblockUser(requireEligiblePrincipal().userId(), userId);
    }

    @GetMapping("/me/blocks")
    public List<ReportingViews.BlockView> listMyBlocks() {
        return reportingService.listMyBlocks(requireEligiblePrincipal().userId());
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
