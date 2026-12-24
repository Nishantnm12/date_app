package com.conversationmarketplace.safety.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.safety.application.SafetyService;
import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.RestrictionView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class SafetyController {
    private final SafetyService safetyService;
    private final SecurityPrincipalAccessor principalAccessor;

    public SafetyController(SafetyService safetyService, SecurityPrincipalAccessor principalAccessor) {
        this.safetyService = safetyService;
        this.principalAccessor = principalAccessor;
    }

    public record ApplyRestrictionRequest(
            @NotNull RestrictionScope scope,
            Instant endsAt,
            @NotBlank String reason
    ) {
    }

    public record LiftRestrictionRequest(@NotBlank String reason) {
    }

    @PostMapping("/users/{id}/restriction-actions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('safety.enforce')")
    public RestrictionView applyRestriction(
            @PathVariable UUID id,
            @RequestBody @Valid ApplyRestrictionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return safetyService.applyRestriction(actor.userId(), id, request.scope(), request.endsAt(), request.reason());
    }

    @GetMapping("/users/{id}/restrictions")
    @PreAuthorize("hasAnyAuthority('safety.enforce', 'moderation.read')")
    public List<RestrictionView> listRestrictions(@PathVariable UUID id) {
        requireStaffMfa();
        return safetyService.listUserRestrictions(id);
    }

    @PostMapping("/restrictions/{id}/lift")
    @PreAuthorize("hasAuthority('safety.enforce')")
    public RestrictionView liftRestriction(
            @PathVariable UUID id,
            @RequestBody @Valid LiftRestrictionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return safetyService.liftRestriction(actor.userId(), id, request.reason());
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
