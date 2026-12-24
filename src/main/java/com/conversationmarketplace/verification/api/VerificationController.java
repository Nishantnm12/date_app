package com.conversationmarketplace.verification.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.verification.application.VerificationService;
import com.conversationmarketplace.verification.contracts.VerificationViews;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class VerificationController {
    private final VerificationService verificationService;
    private final SecurityPrincipalAccessor principalAccessor;

    public VerificationController(
            VerificationService verificationService,
            SecurityPrincipalAccessor principalAccessor) {
        this.verificationService = verificationService;
        this.principalAccessor = principalAccessor;
    }

    public record InitiateVerificationRequest(String provider) {
    }

    @PostMapping("/me/listener-applications/{id}/verification-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationViews.VerificationSessionView initiate(
            @PathVariable UUID id,
            @RequestBody(required = false) @Valid InitiateVerificationRequest request) {
        AuthenticatedPrincipal principal = requireEligiblePrincipal();
        String provider = request == null ? null : request.provider();
        return verificationService.initiateVerification(principal.userId(), id, provider);
    }

    @GetMapping("/me/listener-applications/{id}/verification")
    public VerificationViews.VerificationSessionView getForApplicant(@PathVariable UUID id) {
        AuthenticatedPrincipal principal = requireEligiblePrincipal();
        return verificationService.getForApplicant(principal.userId(), id);
    }

    @GetMapping("/admin/listener-applications/{id}/verification")
    @PreAuthorize("hasAuthority('verification.read')")
    public VerificationViews.VerificationSessionView getForReviewer(@PathVariable UUID id) {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return verificationService.getForReviewer(id);
    }

    @PostMapping("/webhooks/kyc/{provider}")
    public VerificationViews.VerificationSessionView webhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Kyc-Signature", required = false) String signature,
            @RequestBody String rawBody) {
        return verificationService.processWebhook(provider, signature, rawBody);
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
