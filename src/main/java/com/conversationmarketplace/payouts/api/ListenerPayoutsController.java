package com.conversationmarketplace.payouts.api;

import com.conversationmarketplace.payouts.application.PayoutService;
import com.conversationmarketplace.payouts.application.PayoutViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me")
public class ListenerPayoutsController {
    private final PayoutService payoutService;
    private final SecurityPrincipalAccessor principalAccessor;

    public ListenerPayoutsController(PayoutService payoutService, SecurityPrincipalAccessor principalAccessor) {
        this.payoutService = payoutService;
        this.principalAccessor = principalAccessor;
    }

    public record VerifyBeneficiaryRequest(
            @NotBlank String provider,
            @NotBlank String accountTypeHint,
            @NotBlank String destinationInput
    ) {
    }

    public record AcceptPayoutTermsRequest(@NotNull UUID versionId) {
    }

    public record CreatePayoutRequest(@NotNull UUID beneficiaryId, @Min(1) long amountPaise) {
    }

    @PostMapping("/payout-beneficiary-verifications")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutViews.BeneficiaryView verifyBeneficiary(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid VerifyBeneficiaryRequest request) {
        return payoutService.verifyBeneficiary(
                requireListener().userId(),
                request.provider(),
                request.accountTypeHint(),
                request.destinationInput(),
                idempotencyKey);
    }

    @GetMapping("/payout-beneficiary-verifications/{id}")
    public PayoutViews.BeneficiaryView getBeneficiary(@PathVariable UUID id) {
        return payoutService.getMyBeneficiary(requireListener().userId(), id);
    }

    @GetMapping("/payout-terms")
    public PayoutViews.PayoutTermsView getCurrentTerms() {
        return payoutService.getCurrentTerms(requireListener().userId());
    }

    @PostMapping("/payout-terms/acceptances")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutViews.PayoutTermsView acceptTerms(@RequestBody @Valid AcceptPayoutTermsRequest request) {
        return payoutService.acceptCurrentTerms(requireListener().userId(), request.versionId());
    }

    @PostMapping("/payout-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutViews.PayoutRequestView requestPayout(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid CreatePayoutRequest request) {
        return payoutService.requestPayout(
                requireListener().userId(),
                request.beneficiaryId(),
                request.amountPaise(),
                idempotencyKey);
    }

    @GetMapping("/payout-requests")
    public List<PayoutViews.PayoutRequestView> listMyPayouts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return payoutService.listMyPayouts(requireListener().userId(), page, size);
    }

    @GetMapping("/payout-requests/{id}")
    public PayoutViews.PayoutRequestView getMyPayout(@PathVariable UUID id) {
        return payoutService.getMyPayout(requireListener().userId(), id);
    }

    private AuthenticatedPrincipal requireListener() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
