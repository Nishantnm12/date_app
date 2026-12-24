package com.conversationmarketplace.presence.api;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.presence.application.PresenceService;
import com.conversationmarketplace.presence.application.PresenceViews;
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
@RequestMapping("/api/v1")
public class PresenceController {
    private final PresenceService presenceService;
    private final SecurityPrincipalAccessor principalAccessor;

    public PresenceController(PresenceService presenceService, SecurityPrincipalAccessor principalAccessor) {
        this.presenceService = presenceService;
        this.principalAccessor = principalAccessor;
    }

    public record SetAvailabilityRequest(@NotNull Boolean available) {
    }

    public record CreateSlotRequest(@NotNull Instant startsAt, @NotNull Instant endsAt, @NotBlank String timeZone) {
    }

    public record AdminAvailabilityActionRequest(@NotNull Boolean available, @NotBlank String reason) {
    }

    @PutMapping("/me/listener-availability")
    public PresenceViews.AvailabilityView setAvailability(@RequestBody @Valid SetAvailabilityRequest request) {
        return presenceService.setAvailability(requireEligiblePrincipal().userId(), Boolean.TRUE.equals(request.available()));
    }

    @GetMapping("/me/listener-availability")
    public PresenceViews.AvailabilityView getAvailability() {
        return presenceService.getAvailability(requireEligiblePrincipal().userId());
    }

    @PostMapping("/me/listener-presence/heartbeat")
    public PresenceViews.AvailabilityView heartbeat() {
        return presenceService.heartbeat(requireEligiblePrincipal().userId());
    }

    @GetMapping("/me/availability-slots")
    public List<PresenceViews.AvailabilitySlotView> listSlots() {
        return presenceService.listSlots(requireEligiblePrincipal().userId());
    }

    @PostMapping("/me/availability-slots")
    @ResponseStatus(HttpStatus.CREATED)
    public PresenceViews.AvailabilitySlotView createSlot(@RequestBody @Valid CreateSlotRequest request) {
        return presenceService.createSlot(
                requireEligiblePrincipal().userId(), request.startsAt(), request.endsAt(), request.timeZone());
    }

    @DeleteMapping("/me/availability-slots/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSlot(@PathVariable UUID id) {
        presenceService.deleteSlot(requireEligiblePrincipal().userId(), id);
    }

    @GetMapping("/admin/listeners/{id}/availability")
    @PreAuthorize("hasAuthority('availability.manage')")
    public PresenceViews.AvailabilityView adminGetAvailability(@PathVariable UUID id) {
        requireStaffMfa();
        return presenceService.getAvailability(id);
    }

    @PostMapping("/admin/listeners/{id}/availability-actions")
    @PreAuthorize("hasAuthority('availability.manage')")
    public PresenceViews.AvailabilityView adminSetAvailability(
            @PathVariable UUID id,
            @RequestBody @Valid AdminAvailabilityActionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return presenceService.adminSetAvailability(
                actor.userId(), id, Boolean.TRUE.equals(request.available()), request.reason());
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }

    private AuthenticatedPrincipal requireStaffMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
