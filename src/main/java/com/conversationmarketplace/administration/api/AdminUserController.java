package com.conversationmarketplace.administration.api;

import com.conversationmarketplace.administration.application.AdminUserQueryService;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final AdminUserQueryService queryService;
    private final SecurityPrincipalAccessor principalAccessor;

    public AdminUserController(AdminUserQueryService queryService, SecurityPrincipalAccessor principalAccessor) {
        this.queryService = queryService;
        this.principalAccessor = principalAccessor;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('user.read')")
    public List<UserSnapshot> searchUsers(
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) AccountState state,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queryService.searchUsers(principalAccessor.requirePrincipal(), phone, state, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('user.read')")
    public UserSnapshot getUser(@PathVariable UUID id) {
        return queryService.getUser(principalAccessor.requirePrincipal(), id);
    }
}
