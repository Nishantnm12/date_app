package com.conversationmarketplace.discovery.api;

import com.conversationmarketplace.discovery.application.DiscoveryService;
import com.conversationmarketplace.discovery.application.DiscoveryViews;
import com.conversationmarketplace.discovery.contracts.PublicListenerCard;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DiscoveryController {
    private final DiscoveryService discoveryService;
    private final SecurityPrincipalAccessor principalAccessor;

    public DiscoveryController(DiscoveryService discoveryService, SecurityPrincipalAccessor principalAccessor) {
        this.discoveryService = discoveryService;
        this.principalAccessor = principalAccessor;
    }

    public record InstantMatchRequest(UUID intentId, UUID languageId, UUID styleId) {
    }

    public record RankingConfigRequest(
            @NotBlank String version,
            @NotNull @DecimalMin("0.0") BigDecimal intentWeight,
            @NotNull @DecimalMin("0.0") BigDecimal languageWeight,
            @NotNull @DecimalMin("0.0") BigDecimal styleWeight,
            @NotNull @DecimalMin("0.0") BigDecimal availabilityWeight,
            @NotNull @DecimalMin("0.0") BigDecimal reliabilityWeight,
            @NotNull @DecimalMin("0.0") BigDecimal qualityWeight,
            @NotNull @DecimalMin("0.0") BigDecimal repeatWeight,
            @NotBlank String reason
    ) {
    }

    @GetMapping("/listeners")
    public List<PublicListenerCard> discover(
            @RequestParam(required = false) UUID intentId,
            @RequestParam(required = false) UUID languageId,
            @RequestParam(required = false) UUID styleId) {
        return discoveryService.discoverListeners(
                requireEligiblePrincipal().userId(), intentId, languageId, styleId);
    }

    @GetMapping("/listeners/{listenerId}")
    public PublicListenerCard getListener(@PathVariable UUID listenerId) {
        return discoveryService.getListenerCard(requireEligiblePrincipal().userId(), listenerId);
    }

    @PostMapping("/instant-matches")
    public DiscoveryViews.InstantMatchView instantMatch(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) InstantMatchRequest request) {
        UUID intentId = request == null ? null : request.intentId();
        UUID languageId = request == null ? null : request.languageId();
        UUID styleId = request == null ? null : request.styleId();
        return discoveryService.instantMatch(
                requireEligiblePrincipal().userId(), idempotencyKey, intentId, languageId, styleId);
    }

    @PostMapping("/admin/ranking-configurations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ranking.manage')")
    public DiscoveryViews.RankingConfigView publishRanking(@RequestBody @Valid RankingConfigRequest request) {
        AuthenticatedPrincipal actor = requireStaffMfa();
        return discoveryService.publishRankingConfig(
                actor.userId(),
                request.version(),
                request.intentWeight(),
                request.languageWeight(),
                request.styleWeight(),
                request.availabilityWeight(),
                request.reliabilityWeight(),
                request.qualityWeight(),
                request.repeatWeight(),
                request.reason());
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
