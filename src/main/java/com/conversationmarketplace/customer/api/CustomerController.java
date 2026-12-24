package com.conversationmarketplace.customer.api;

import com.conversationmarketplace.customer.application.CustomerService;
import com.conversationmarketplace.customer.application.CustomerViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me")
public class CustomerController {
    private final CustomerService customerService;
    private final SecurityPrincipalAccessor principalAccessor;

    public CustomerController(CustomerService customerService, SecurityPrincipalAccessor principalAccessor) {
        this.customerService = customerService;
        this.principalAccessor = principalAccessor;
    }

    public record UpsertProfileRequest(
            @NotBlank String displayName,
            @NotNull UUID avatarId,
            Long dailySpendLimitPaise,
            Long weeklySpendLimitPaise
    ) {
    }

    public record DialectRequest(@NotNull UUID languageId, @NotNull UUID dialectId) {
    }

    public record UpsertPreferencesRequest(
            @NotNull UUID intentId,
            @NotNull UUID preferredStyleId,
            @NotEmpty List<@NotNull UUID> languageIds,
            @Valid List<DialectRequest> dialects,
            List<@NotNull UUID> tagIds
    ) {
    }

    @GetMapping("/customer-profile")
    public CustomerViews.CustomerProfileView getProfile() {
        return customerService.getProfile(requireEligiblePrincipal().userId());
    }

    @PutMapping("/customer-profile")
    public CustomerViews.CustomerProfileView upsertProfile(@RequestBody @Valid UpsertProfileRequest request) {
        return customerService.upsertProfile(
                requireEligiblePrincipal().userId(),
                request.displayName(),
                request.avatarId(),
                request.dailySpendLimitPaise(),
                request.weeklySpendLimitPaise());
    }

    @GetMapping("/preferences")
    public CustomerViews.CustomerPreferencesView getPreferences() {
        return customerService.getPreferences(requireEligiblePrincipal().userId());
    }

    @PutMapping("/preferences")
    public CustomerViews.CustomerPreferencesView upsertPreferences(@RequestBody @Valid UpsertPreferencesRequest request) {
        List<CustomerViews.DialectSelection> dialects = request.dialects() == null
                ? List.of()
                : request.dialects().stream()
                .map(d -> new CustomerViews.DialectSelection(d.languageId(), d.dialectId()))
                .toList();
        return customerService.upsertPreferences(
                requireEligiblePrincipal().userId(),
                request.intentId(),
                request.preferredStyleId(),
                request.languageIds(),
                dialects,
                request.tagIds());
    }

    @GetMapping("/repeat-listeners")
    public List<CustomerViews.RepeatListenerView> listRepeatListeners() {
        return customerService.listRepeatListeners(requireEligiblePrincipal().userId());
    }

    @PutMapping("/repeat-listeners/{listenerId}")
    public CustomerViews.RepeatListenerView addRepeatListener(@PathVariable UUID listenerId) {
        return customerService.addRepeatListener(requireEligiblePrincipal().userId(), listenerId);
    }

    @DeleteMapping("/repeat-listeners/{listenerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRepeatListener(@PathVariable UUID listenerId) {
        customerService.removeRepeatListener(requireEligiblePrincipal().userId(), listenerId);
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
