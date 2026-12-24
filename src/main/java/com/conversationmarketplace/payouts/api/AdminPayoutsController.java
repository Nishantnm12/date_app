package com.conversationmarketplace.payouts.api;

import com.conversationmarketplace.payouts.application.PayoutService;
import com.conversationmarketplace.payouts.application.PayoutViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminPayoutsController {
    private final PayoutService payoutService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AdminPayoutsController(PayoutService payoutService, SecurityPrincipalAccessor principalAccessor) {
        this.payoutService = payoutService;
        this.principalAccessor = principalAccessor;
    }

    public record PublishTermsRequest(
            @NotBlank String version,
            @Min(0) long thresholdPaise,
            @NotBlank String frequency,
            @NotBlank String deductionPolicyRef,
            @NotBlank String cutoffPolicyRef,
            Instant effectiveAt
    ) {
    }

    public record DecidePayoutRequest(boolean approve, @NotBlank String reason) {
    }

    public record PlaceHoldRequest(UUID caseId, String ruleVersion, @NotBlank String reason, Instant endsAt) {
    }

    public record ReleaseHoldRequest(@NotBlank String reason) {
    }

    @PostMapping("/payout-terms/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('payout.review')")
    public PayoutViews.PayoutTermsView publishTerms(@RequestBody @Valid PublishTermsRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return payoutService.publishTermsVersion(
                actor.userId(),
                request.version(),
                request.thresholdPaise(),
                request.frequency(),
                request.deductionPolicyRef(),
                request.cutoffPolicyRef(),
                request.effectiveAt());
    }

    @GetMapping("/payout-requests")
    @PreAuthorize("hasAuthority('payout.review')")
    public List<PayoutViews.PayoutRequestView> listPayouts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireStaffMfa();
        return payoutService.listAdminPayouts(page, size);
    }

    @PostMapping("/payout-requests/{id}/decisions")
    @PreAuthorize("hasAuthority('payout.review')")
    public PayoutViews.PayoutRequestView decidePayout(
            @PathVariable UUID id,
            @RequestBody @Valid DecidePayoutRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return payoutService.decidePayout(actor.userId(), id, request.approve(), request.reason());
    }

    @PostMapping("/listeners/{id}/payout-holds")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('payout.hold')")
    public PayoutViews.PayoutHoldView placeHold(
            @PathVariable UUID id,
            @RequestBody @Valid PlaceHoldRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return payoutService.createHold(
                actor.userId(), id, request.caseId(), request.ruleVersion(), request.reason(), request.endsAt());
    }

    @PostMapping("/payout-holds/{id}/releases")
    @PreAuthorize("hasAuthority('payout.hold')")
    public PayoutViews.PayoutHoldView releaseHold(
            @PathVariable UUID id,
            @RequestBody @Valid ReleaseHoldRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return payoutService.releaseHold(actor.userId(), id, request.reason());
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
