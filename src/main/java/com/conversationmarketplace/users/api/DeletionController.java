package com.conversationmarketplace.users.api;

import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.users.application.AccountDeletionService;
import com.conversationmarketplace.users.application.UserViews;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DeletionController {
    private final AccountDeletionService deletionService;
    private final SecurityPrincipalAccessor principalAccessor;

    public DeletionController(
            AccountDeletionService deletionService,
            SecurityPrincipalAccessor principalAccessor) {
        this.deletionService = deletionService;
        this.principalAccessor = principalAccessor;
    }

    public record PublicDeletionRequest(@NotBlank String phone) {
    }

    @PostMapping("/me/deletion-requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public UserViews.DeletionRequestView requestInAppDeletion() {
        return deletionService.requestInAppDeletion(principalAccessor.requirePrincipal().userId());
    }

    @GetMapping("/me/deletion-requests/{id}")
    public UserViews.DeletionRequestView getDeletionRequest(@PathVariable UUID id) {
        return deletionService.getDeletionRequest(principalAccessor.requirePrincipal().userId(), id);
    }

    @PostMapping("/public/deletion-requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> requestPublicDeletion(@RequestBody @Valid PublicDeletionRequest request) {
        deletionService.requestPublicDeletion(request.phone());
        return Map.of("status", "ACCEPTED", "message", "If an eligible account exists, verification instructions have been issued.");
    }

    @PostMapping("/public/deletion-requests/{opaqueToken}/ownership-verification")
    public UserViews.DeletionRequestView verifyPublicDeletionOwnership(@PathVariable String opaqueToken) {
        return deletionService.verifyPublicDeletionOwnership(opaqueToken);
    }
}
