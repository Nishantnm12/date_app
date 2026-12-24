package com.conversationmarketplace.users.api;

import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserViews;
import com.conversationmarketplace.users.contracts.PolicyKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/me")
public class UserProfileController {
    private final UserAccountService userAccountService;
    private final SecurityPrincipalAccessor principalAccessor;

    public UserProfileController(
            UserAccountService userAccountService,
            SecurityPrincipalAccessor principalAccessor) {
        this.userAccountService = userAccountService;
        this.principalAccessor = principalAccessor;
    }

    public record UpdateProfileRequest(
            @Size(min = 1, max = 80) String displayName,
            @Size(min = 2, max = 16) String locale
    ) {
    }

    public record AcceptConsentRequest(@NotNull PolicyKind kind, @NotBlank String version) {
    }

    @GetMapping
    public UserViews.ProfileView getMe() {
        return userAccountService.getMe(principalAccessor.requirePrincipal().userId());
    }

    @PatchMapping("/profile")
    public UserViews.ProfileView updateProfile(@RequestBody @Valid UpdateProfileRequest request) {
        return userAccountService.updateProfile(
                principalAccessor.requirePrincipal().userId(),
                request.displayName(),
                request.locale());
    }

    @GetMapping("/consents")
    public List<UserViews.ConsentView> getConsents() {
        return userAccountService.getConsents(principalAccessor.requirePrincipal().userId());
    }

    @PostMapping("/consents")
    public UserViews.ConsentView acceptConsent(@RequestBody @Valid AcceptConsentRequest request) {
        return userAccountService.acceptConsent(
                principalAccessor.requirePrincipal().userId(),
                request.kind(),
                request.version());
    }
}
