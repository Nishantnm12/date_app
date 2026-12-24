package com.conversationmarketplace.users.api;

import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.application.UserViews;
import com.conversationmarketplace.users.contracts.PolicyKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/onboarding")
public class OnboardingController {
    private final UserOnboardingService onboardingService;
    private final SecurityPrincipalAccessor principalAccessor;

    public OnboardingController(
            UserOnboardingService onboardingService,
            SecurityPrincipalAccessor principalAccessor) {
        this.onboardingService = onboardingService;
        this.principalAccessor = principalAccessor;
    }

    public record AgeAttestationRequest(@NotNull Boolean confirmedAdult) {
    }

    public record ConsentItemRequest(@NotNull PolicyKind kind, @NotBlank String version) {
    }

    public record ConsentsRequest(@NotEmpty @Valid List<ConsentItemRequest> consents) {
    }

    @PostMapping("/age-attestations")
    public UserViews.ProfileView attestAdult(@RequestBody @Valid AgeAttestationRequest request) {
        var principal = principalAccessor.requirePrincipal();
        return onboardingService.attestAdult(principal.userId(), Boolean.TRUE.equals(request.confirmedAdult()));
    }

    @PostMapping("/consents")
    public List<UserViews.ConsentView> acceptConsents(@RequestBody @Valid ConsentsRequest request) {
        var principal = principalAccessor.requirePrincipal();
        var items = request.consents().stream()
                .map(c -> new UserOnboardingService.PolicyAcceptanceItem(c.kind(), c.version()))
                .toList();
        return onboardingService.acceptConsents(principal.userId(), items);
    }

    @PostMapping("/completion")
    public UserViews.ProfileView completeOnboarding() {
        var principal = principalAccessor.requirePrincipal();
        return onboardingService.completeOnboarding(principal.userId());
    }
}
