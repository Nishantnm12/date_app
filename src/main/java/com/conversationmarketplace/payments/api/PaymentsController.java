package com.conversationmarketplace.payments.api;

import com.conversationmarketplace.payments.application.PaymentService;
import com.conversationmarketplace.payments.application.PaymentViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PaymentsController {
    private final PaymentService paymentService;
    private final SecurityPrincipalAccessor principalAccessor;

    public PaymentsController(PaymentService paymentService, SecurityPrincipalAccessor principalAccessor) {
        this.paymentService = paymentService;
        this.principalAccessor = principalAccessor;
    }

    public record CreatePaymentOrderRequest(String provider, @Min(1) long amountPaise) {
    }

    @PostMapping("/payment-orders")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentViews.PaymentOrderView createOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid CreatePaymentOrderRequest request) {
        AuthenticatedPrincipal principal = requireEligiblePrincipal();
        return paymentService.createOrder(principal.userId(), request.provider(), request.amountPaise(), idempotencyKey);
    }

    @GetMapping("/me/payments")
    public List<PaymentViews.PaymentOrderView> listMyPayments() {
        return paymentService.listMyPayments(requireEligiblePrincipal().userId());
    }

    @GetMapping("/me/payments/{id}")
    public PaymentViews.PaymentOrderView getMyPayment(@PathVariable UUID id) {
        return paymentService.getMyPayment(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/webhooks/payments/{provider}")
    public PaymentViews.WebhookAckView webhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Payment-Signature", required = false) String signature,
            @RequestBody String rawBody) {
        return paymentService.processWebhook(provider, signature, rawBody);
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
