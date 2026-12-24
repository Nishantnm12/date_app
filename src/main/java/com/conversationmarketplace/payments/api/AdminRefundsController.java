package com.conversationmarketplace.payments.api;

import com.conversationmarketplace.payments.application.PaymentViews;
import com.conversationmarketplace.payments.application.RefundService;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminRefundsController {
    private final RefundService refundService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AdminRefundsController(RefundService refundService, SecurityPrincipalAccessor principalAccessor) {
        this.refundService = refundService;
        this.principalAccessor = principalAccessor;
    }

    public record CreateRefundReviewRequest(@NotNull UUID paymentId, @Min(1) long amountPaise, @NotBlank String reason) {
    }

    public record RefundReviewDecisionRequest(boolean approve, @NotBlank String reason) {
    }

    public record ExecuteRefundRequest(@Min(1) long amountPaise, @NotBlank String reason, UUID reviewId) {
    }

    @GetMapping("/refund-reviews")
    @PreAuthorize("hasAuthority('refund.review')")
    public List<PaymentViews.RefundReviewView> listReviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireStaffMfa();
        return refundService.listReviews(page, size);
    }

    @PostMapping("/refund-reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('refund.review')")
    public PaymentViews.RefundReviewView createReview(@RequestBody @Valid CreateRefundReviewRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return refundService.createReview(actor.userId(), request.paymentId(), request.amountPaise(), request.reason());
    }

    @PostMapping("/refund-reviews/{id}/decisions")
    @PreAuthorize("hasAuthority('refund.review')")
    public PaymentViews.RefundReviewView decideReview(
            @PathVariable UUID id,
            @RequestBody @Valid RefundReviewDecisionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return refundService.decideReview(actor.userId(), id, request.approve(), request.reason());
    }

    @PostMapping("/payments/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('refund.execute')")
    public PaymentViews.RefundView executeRefund(
            @PathVariable UUID id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid ExecuteRefundRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return refundService.executeRefund(
                actor.userId(), id, request.amountPaise(), request.reason(), request.reviewId(), idempotencyKey);
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
