package com.conversationmarketplace.identity.api;

import com.conversationmarketplace.identity.application.IdentityViews;
import com.conversationmarketplace.identity.application.MfaService;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminMfaController {
    private final MfaService mfaService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AdminMfaController(MfaService mfaService, SecurityPrincipalAccessor principalAccessor) {
        this.mfaService = mfaService;
        this.principalAccessor = principalAccessor;
    }

    public record EnrollMfaRequest(String label) {
    }

    public record ConfirmMfaRequest(@NotBlank @Pattern(regexp = "^\\d{6}$") String code) {
    }

    public record VerifyMfaChallengeRequest(
            @NotNull UUID challengeId,
            @NotBlank @Pattern(regexp = "^\\d{6}$") String code
    ) {
    }

    @PostMapping("/me/mfa/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public IdentityViews.MfaEnrollmentView enroll(@RequestBody(required = false) EnrollMfaRequest request) {
        var principal = principalAccessor.requirePrincipal();
        String label = request == null ? null : request.label();
        return mfaService.enrollTotp(principal.userId(), label);
    }

    @PostMapping("/me/mfa/enrollments/{id}/confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable UUID id, @RequestBody @Valid ConfirmMfaRequest request) {
        var principal = principalAccessor.requirePrincipal();
        mfaService.confirmEnrollment(principal.userId(), id, request.code());
    }

    @DeleteMapping("/me/mfa/enrollments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID id) {
        var principal = principalAccessor.requirePrincipal();
        mfaService.revokeEnrollment(principal.userId(), id);
    }

    @PostMapping("/auth/mfa/challenges")
    @ResponseStatus(HttpStatus.CREATED)
    public IdentityViews.MfaChallengeView createChallenge() {
        var principal = principalAccessor.requirePrincipal();
        return mfaService.createChallenge(principal.userId(), principal.authSessionId());
    }

    @PostMapping("/auth/mfa/verifications")
    public IdentityViews.AuthTokenResult verifyChallenge(@RequestBody @Valid VerifyMfaChallengeRequest request) {
        var principal = principalAccessor.requirePrincipal();
        return mfaService.verifyChallenge(
                principal.userId(), principal.authSessionId(), request.challengeId(), request.code());
    }
}
