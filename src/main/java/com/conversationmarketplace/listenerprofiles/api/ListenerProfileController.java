package com.conversationmarketplace.listenerprofiles.api;

import com.conversationmarketplace.listenerprofiles.application.ListenerProfileService;
import com.conversationmarketplace.listenerprofiles.application.ListenerProfileViews;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileSnapshot;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ListenerProfileController {
    private final ListenerProfileService profileService;
    private final SecurityPrincipalAccessor principalAccessor;

    public ListenerProfileController(
            ListenerProfileService profileService,
            SecurityPrincipalAccessor principalAccessor) {
        this.profileService = profileService;
        this.principalAccessor = principalAccessor;
    }

    public record AuthorizeVoiceUploadRequest(@NotBlank String mime) {
    }

    public record RegisterVoiceAssetRequest(
            @NotBlank String objectKey,
            @NotBlank String mime,
            @Min(1) long bytes,
            @Min(1) int durationSeconds,
            @NotBlank String checksum
    ) {
    }

    public record VoiceModerationDecisionRequest(@NotNull Boolean approved, @NotBlank String reason) {
    }

    public record UpdateOwnListenerProfileRequest(String displayName, String bio) {
    }

    public record ConfigureRateRequest(
            @Min(0) long paisePerMinute,
            @NotNull Instant effectiveFrom,
            @NotBlank String policyVersion,
            @NotBlank String reason
    ) {
    }

    public record ProfileDecisionRequest(@NotBlank String action, @NotBlank String reason) {
    }

    @PostMapping("/me/listener-applications/{id}/voice-upload-authorizations")
    @ResponseStatus(HttpStatus.CREATED)
    public ListenerProfileViews.VoiceUploadAuthView authorizeVoiceUpload(
            @PathVariable UUID id,
            @RequestBody @Valid AuthorizeVoiceUploadRequest request) {
        return profileService.authorizeVoiceUpload(requireEligiblePrincipal().userId(), id, request.mime());
    }

    @PostMapping("/me/listener-applications/{id}/voice-assets")
    @ResponseStatus(HttpStatus.CREATED)
    public ListenerProfileViews.VoiceAssetView registerVoiceAsset(
            @PathVariable UUID id,
            @RequestBody @Valid RegisterVoiceAssetRequest request) {
        return profileService.registerVoiceAsset(
                requireEligiblePrincipal().userId(),
                id,
                request.objectKey(),
                request.mime(),
                request.bytes(),
                request.durationSeconds(),
                request.checksum());
    }

    @GetMapping("/me/listener-profile")
    public ListenerProfileSnapshot getOwnProfile() {
        return profileService.getOwnProfile(requireEligiblePrincipal().userId());
    }

    @PatchMapping("/me/listener-profile")
    public ListenerProfileSnapshot updateOwnProfile(@RequestBody @Valid UpdateOwnListenerProfileRequest request) {
        return profileService.updateOwnProfile(
                requireEligiblePrincipal().userId(), request.displayName(), request.bio());
    }

    @PostMapping("/admin/listener-applications/{id}/voice-assets/{assetId}/decisions")
    @PreAuthorize("hasAuthority('listener.review')")
    public ListenerProfileViews.VoiceAssetView decideVoiceAsset(
            @PathVariable UUID id,
            @PathVariable UUID assetId,
            @RequestBody @Valid VoiceModerationDecisionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return profileService.moderateVoiceAsset(
                actor.userId(), id, assetId, Boolean.TRUE.equals(request.approved()), request.reason());
    }

    @PostMapping("/admin/listeners/{id}/rate-configurations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('listener.rate.manage')")
    public ListenerProfileViews.RateConfigurationView configureRate(
            @PathVariable UUID id,
            @RequestBody @Valid ConfigureRateRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return profileService.configureFutureRate(
                actor.userId(), id, request.paisePerMinute(),
                request.effectiveFrom(), request.policyVersion(), request.reason());
    }

    @GetMapping("/admin/listeners/{id}/rate-configurations")
    @PreAuthorize("hasAnyAuthority('listener.rate.manage', 'listener.review')")
    public List<ListenerProfileViews.RateConfigurationView> listRates(@PathVariable UUID id) {
        requireStaffMfa();
        return profileService.listRates(id);
    }

    @PostMapping("/admin/listeners/{id}/profile-decisions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('listener.review')")
    public void decideListenerProfile(
            @PathVariable UUID id,
            @RequestBody @Valid ProfileDecisionRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        switch (request.action().trim().toUpperCase()) {
            case "SUSPEND" -> profileService.suspendListener(actor.userId(), id, request.reason());
            case "ACTIVATE" -> profileService.reactivateListener(actor.userId(), id, request.reason());
            default -> throw new ApiProblemException(400, "INVALID_PROFILE_ACTION", "Action must be SUSPEND or ACTIVATE.");
        }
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
