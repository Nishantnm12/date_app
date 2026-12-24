package com.conversationmarketplace.reconciliation.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.reconciliation.application.ReconciliationService;
import com.conversationmarketplace.reconciliation.application.ReconciliationViews;
import com.conversationmarketplace.reconciliation.domain.ReconciliationRules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class ReconciliationController {
    private final ReconciliationService reconciliationService;
    private final SecurityPrincipalAccessor principalAccessor;

    public ReconciliationController(
            ReconciliationService reconciliationService,
            SecurityPrincipalAccessor principalAccessor) {
        this.reconciliationService = reconciliationService;
        this.principalAccessor = principalAccessor;
    }

    public record StatementEntryDto(
            @NotNull ReconciliationRules.ItemType type,
            @NotBlank String providerRef,
            long amountPaise,
            @NotBlank String observedStatus
    ) {
    }

    public record RunReconciliationRequest(
            @NotBlank String provider,
            @NotNull Instant periodStart,
            @NotNull Instant periodEnd,
            List<@Valid StatementEntryDto> statementEntries
    ) {
    }

    public record ResolveItemRequest(@NotBlank String action, @NotBlank String reason) {
    }

    @GetMapping("/reconciliations")
    @PreAuthorize("hasAuthority('finance.reconcile')")
    public List<ReconciliationViews.ReconciliationRunView> listRuns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireStaffMfa();
        return reconciliationService.listRuns(page, size);
    }

    @PostMapping("/reconciliations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('finance.reconcile')")
    public ReconciliationViews.ReconciliationRunView triggerRun(@RequestBody @Valid RunReconciliationRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        List<ReconciliationRules.StatementEntry> entries = request.statementEntries() == null
                ? List.of()
                : request.statementEntries().stream()
                        .map(s -> new ReconciliationRules.StatementEntry(
                                s.type(), s.providerRef(), s.amountPaise(), s.observedStatus()))
                        .toList();
        return reconciliationService.runReconciliation(
                actor.userId(), request.provider(), request.periodStart(), request.periodEnd(), entries);
    }

    @GetMapping("/reconciliations/{id}/items")
    @PreAuthorize("hasAuthority('finance.reconcile')")
    public List<ReconciliationViews.ReconciliationItemView> listItems(@PathVariable UUID id) {
        requireStaffMfa();
        return reconciliationService.listRunItems(id);
    }

    @PostMapping("/reconciliation-items/{id}/resolutions")
    @PreAuthorize("hasAuthority('finance.reconcile')")
    public ReconciliationViews.ReconciliationItemView resolveItem(
            @PathVariable UUID id,
            @RequestBody @Valid ResolveItemRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return reconciliationService.resolveItem(actor.userId(), id, request.action(), request.reason());
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
