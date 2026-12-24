package com.conversationmarketplace.administration.api;

import com.conversationmarketplace.administration.application.AdminViews;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminRbacController {
    private final RbacService rbacService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AdminRbacController(RbacService rbacService, SecurityPrincipalAccessor principalAccessor) {
        this.rbacService = rbacService;
        this.principalAccessor = principalAccessor;
    }

    public record RoleMutationRequest(@NotBlank String roleCode, @NotBlank String reason) {
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('rbac.manage')")
    public List<AdminViews.RoleView> listRoles() {
        requireMfa();
        return rbacService.listRoles();
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('rbac.manage')")
    public List<AdminViews.PermissionView> listPermissions() {
        requireMfa();
        return rbacService.listPermissions();
    }

    @PostMapping("/users/{id}/role-grants")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('rbac.manage')")
    public AdminViews.UserRoleAssignmentView grantRole(
            @PathVariable UUID id,
            @RequestBody @Valid RoleMutationRequest request) {
        AuthenticatedPrincipal actor = requireMfa();
        return rbacService.grantRole(actor.userId(), id, request.roleCode(), request.reason());
    }

    @PostMapping("/users/{id}/role-revocations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('rbac.manage')")
    public void revokeRole(
            @PathVariable UUID id,
            @RequestBody @Valid RoleMutationRequest request) {
        AuthenticatedPrincipal actor = requireMfa();
        rbacService.revokeRole(actor.userId(), id, request.roleCode(), request.reason());
    }

    private AuthenticatedPrincipal requireMfa() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (!principal.mfaVerified()) {
            throw new ApiProblemException(403, "MFA_REQUIRED", "Staff MFA verification is required.");
        }
        return principal;
    }
}
