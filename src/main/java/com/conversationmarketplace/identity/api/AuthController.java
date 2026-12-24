package com.conversationmarketplace.identity.api;

import com.conversationmarketplace.identity.application.AuthService;
import com.conversationmarketplace.identity.application.IdentityViews;
import com.conversationmarketplace.identity.contracts.OtpPurpose;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService authService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AuthController(AuthService authService, SecurityPrincipalAccessor principalAccessor) {
        this.authService = authService;
        this.principalAccessor = principalAccessor;
    }

    public record OtpRequest(@NotBlank String phone, @NotNull OtpPurpose purpose) {
    }

    public record OtpVerificationRequest(
            @NotNull UUID challengeId,
            @NotBlank String phone,
            @NotBlank @Pattern(regexp = "^\\d{6}$") String code,
            String deviceRef
    ) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    @PostMapping("/auth/otp/requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public IdentityViews.OtpRequestResult requestOtp(@RequestBody @Valid OtpRequest request) {
        return authService.requestOtp(request.phone(), request.purpose());
    }

    @PostMapping("/auth/otp/verifications")
    public IdentityViews.AuthTokenResult verifyOtp(@RequestBody @Valid OtpVerificationRequest request) {
        return authService.verifyOtp(request.challengeId(), request.phone(), request.code(), request.deviceRef());
    }

    @PostMapping("/auth/refresh")
    public IdentityViews.AuthTokenResult refresh(@RequestBody @Valid RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        var principal = principalAccessor.requirePrincipal();
        authService.logout(principal.userId(), principal.authSessionId());
    }

    @PostMapping("/auth/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll() {
        var principal = principalAccessor.requirePrincipal();
        authService.logoutAll(principal.userId());
    }

    @GetMapping("/me/auth-sessions")
    public List<IdentityViews.AuthSessionView> listSessions() {
        var principal = principalAccessor.requirePrincipal();
        return authService.listSessions(principal.userId());
    }

    @DeleteMapping("/me/auth-sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@PathVariable UUID id) {
        var principal = principalAccessor.requirePrincipal();
        authService.revokeSession(principal.userId(), id);
    }
}
