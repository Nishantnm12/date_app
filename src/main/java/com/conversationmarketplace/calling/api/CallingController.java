package com.conversationmarketplace.calling.api;

import com.conversationmarketplace.calling.application.CallingService;
import com.conversationmarketplace.calling.application.CallingViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.rtc.contracts.RtcContract;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CallingController {
    private final CallingService callingService;
    private final SecurityPrincipalAccessor principalAccessor;

    public CallingController(CallingService callingService, SecurityPrincipalAccessor principalAccessor) {
        this.callingService = callingService;
        this.principalAccessor = principalAccessor;
    }

    public record CreateQuoteRequest(
            @NotNull UUID listenerId,
            @NotNull UUID intentId,
            @NotNull UUID languageId,
            UUID dialectId,
            UUID styleId,
            Long authorizedCeilingPaise
    ) {
    }

    public record CreateSessionRequest(@NotNull UUID quoteId) {
    }

    public record AcceptSessionRequest(Long expectedEpoch) {
    }

    public record TerminateSessionRequest(String reason) {
    }

    public record FeedbackRequest(@Min(1) @Max(5) int rating, String comment) {
    }

    @PostMapping("/session-quotes")
    @ResponseStatus(HttpStatus.CREATED)
    public CallingViews.SessionQuoteView createQuote(@RequestBody @Valid CreateQuoteRequest request) {
        return callingService.createQuote(
                requireEligiblePrincipal().userId(),
                request.listenerId(),
                request.intentId(),
                request.languageId(),
                request.dialectId(),
                request.styleId(),
                request.authorizedCeilingPaise());
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public CallingViews.SessionView createSession(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid CreateSessionRequest request) {
        return callingService.createSession(requireEligiblePrincipal().userId(), request.quoteId(), idempotencyKey);
    }

    @GetMapping("/sessions/{id}")
    public CallingViews.SessionView getSession(@PathVariable UUID id) {
        return callingService.getSession(requireEligiblePrincipal().userId(), id);
    }

    @GetMapping("/me/sessions")
    public List<CallingViews.SessionView> listMySessions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return callingService.listMySessions(requireEligiblePrincipal().userId(), page, size);
    }

    @PostMapping("/sessions/{id}/acceptance")
    public CallingViews.SessionView accept(
            @PathVariable UUID id,
            @RequestBody(required = false) AcceptSessionRequest request) {
        Long epoch = request == null ? null : request.expectedEpoch();
        return callingService.acceptSession(requireEligiblePrincipal().userId(), id, epoch);
    }

    @PostMapping("/sessions/{id}/decline")
    public CallingViews.SessionView decline(@PathVariable UUID id) {
        return callingService.declineSession(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/sessions/{id}/cancellation")
    public CallingViews.SessionView cancel(@PathVariable UUID id) {
        return callingService.cancelSession(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/sessions/{id}/termination")
    public CallingViews.SessionView terminate(
            @PathVariable UUID id,
            @RequestBody(required = false) TerminateSessionRequest request) {
        String reason = request == null ? null : request.reason();
        return callingService.terminateSession(requireEligiblePrincipal().userId(), id, reason);
    }

    @PostMapping("/sessions/{id}/rtc-tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public RtcContract.RtcTokenView mintRtcToken(@PathVariable UUID id) {
        return callingService.mintRtcToken(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/sessions/{id}/heartbeat")
    public CallingViews.HeartbeatAckView heartbeat(@PathVariable UUID id) {
        return callingService.heartbeat(requireEligiblePrincipal().userId(), id);
    }

    @PostMapping("/sessions/{id}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public CallingViews.FeedbackView feedback(
            @PathVariable UUID id,
            @RequestBody @Valid FeedbackRequest request) {
        return callingService.submitFeedback(
                requireEligiblePrincipal().userId(), id, request.rating(), request.comment());
    }

    private AuthenticatedPrincipal requireEligiblePrincipal() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
        return principal;
    }
}
