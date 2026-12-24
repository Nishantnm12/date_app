package com.conversationmarketplace.administration.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.administration.domain.RbacRules;
import com.conversationmarketplace.administration.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RbacService implements RoleAuthorizationContract {
    private final RoleJpaRepository roleRepository;
    private final PermissionJpaRepository permissionRepository;
    private final UserRoleJpaRepository userRoleRepository;
    private final UserAccountContract userAccountContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public RbacService(
            RoleJpaRepository roleRepository,
            PermissionJpaRepository permissionRepository,
            UserRoleJpaRepository userRoleRepository,
            UserAccountContract userAccountContract,
            EventOutbox outbox) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.userAccountContract = userAccountContract;
        this.outbox = outbox;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> resolvePermissions(UUID userId) {
        return userRoleRepository.findByUserId(userId).stream()
                .flatMap(ur -> ur.getRole().getPermissions().stream())
                .map(PermissionEntity::getCode)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> resolveRoleCodes(UUID userId) {
        return userRoleRepository.findByUserId(userId).stream()
                .map(ur -> ur.getRole().getCode())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasStaffRole(UUID userId) {
        return userRoleRepository.findByUserId(userId).stream()
                .anyMatch(ur -> ur.getRole().isStaffRole());
    }

    @Override
    @Transactional
    public void assignDefaultCustomerRole(UUID userId) {
        if (userRoleRepository.existsByUserIdAndRole_Code(userId, RbacRules.ROLE_CUSTOMER)) {
            return;
        }
        RoleEntity customerRole = roleRepository.findByCode(RbacRules.ROLE_CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Missing baseline CUSTOMER role"));
        userRoleRepository.save(new UserRoleEntity(
                UUID.randomUUID(), userId, customerRole, null, "Onboarding completion", clock.instant()));
    }

    @Override
    @Transactional
    public void grantListenerRoleOnApproval(UUID reviewerId, UUID listenerUserId, UUID applicationId) {
        if (userRoleRepository.existsByUserIdAndRole_Code(listenerUserId, RbacRules.ROLE_LISTENER)) {
            return;
        }
        RoleEntity listenerRole = roleRepository.findByCode(RbacRules.ROLE_LISTENER)
                .orElseThrow(() -> new IllegalStateException("Missing LISTENER role"));
        Instant now = clock.instant();
        userRoleRepository.save(new UserRoleEntity(
                UUID.randomUUID(), listenerUserId, listenerRole, reviewerId,
                "Listener application approved: " + applicationId, now));
        userAccountContract.incrementEligibilityVersion(listenerUserId);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "rbac",
                listenerUserId,
                "rbac.listener_activated",
                "{\"applicationId\":\"" + applicationId + "\"}",
                now));
    }

    @Override
    @Transactional
    public void revokeListenerRoleOnSuspension(UUID actorId, UUID listenerUserId, String reason) {
        userRoleRepository.findByUserIdAndRole_Code(listenerUserId, RbacRules.ROLE_LISTENER)
                .ifPresent(assignment -> {
                    userRoleRepository.delete(assignment);
                    userAccountContract.incrementEligibilityVersion(listenerUserId);
                    outbox.append(new OutboxEvent(
                            UUID.randomUUID(),
                            "rbac",
                            listenerUserId,
                            "rbac.listener_revoked",
                            "{\"reason\":\"" + reason.replace("\"", "'") + "\"}",
                            clock.instant()));
                });
    }

    @Transactional(readOnly = true)
    public List<AdminViews.RoleView> listRoles() {
        return roleRepository.findAll().stream()
                .map(r -> new AdminViews.RoleView(
                        r.getId(),
                        r.getCode(),
                        r.getDescription(),
                        r.isStaffRole(),
                        r.getPermissions().stream().map(PermissionEntity::getCode).collect(Collectors.toUnmodifiableSet())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminViews.PermissionView> listPermissions() {
        return permissionRepository.findAll().stream()
                .map(p -> new AdminViews.PermissionView(p.getId(), p.getCode(), p.getDescription()))
                .toList();
    }

    @Transactional
    public AdminViews.UserRoleAssignmentView grantRole(UUID actorId, UUID targetUserId, String roleCode, String reason) {
        try {
            RbacRules.validateGrant(actorId, targetUserId, roleCode, reason);
        } catch (IllegalArgumentException ex) {
            throw mapRuleException(ex.getMessage());
        }
        userAccountContract.findById(targetUserId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "Target user not found."));
        RoleEntity role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new ApiProblemException(404, "ROLE_NOT_FOUND", "Role not found."));
        var existing = userRoleRepository.findByUserIdAndRole_Code(targetUserId, roleCode);
        if (existing.isPresent()) {
            throw new ApiProblemException(409, "ROLE_ALREADY_GRANTED", "User already holds this role.");
        }
        Instant now = clock.instant();
        UserRoleEntity saved = userRoleRepository.save(
                new UserRoleEntity(UUID.randomUUID(), targetUserId, role, actorId, reason.trim(), now));
        userAccountContract.incrementEligibilityVersion(targetUserId);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "rbac",
                targetUserId,
                "rbac.role_granted",
                "{\"roleCode\":\"" + role.getCode() + "\"}",
                now));
        return new AdminViews.UserRoleAssignmentView(
                saved.getId(), saved.getUserId(), role.getCode(), saved.getGrantedBy(), saved.getReason(), saved.getCreatedAt());
    }

    @Transactional
    public void revokeRole(UUID actorId, UUID targetUserId, String roleCode, String reason) {
        try {
            RbacRules.validateRevocation(actorId, targetUserId, roleCode, reason);
        } catch (IllegalArgumentException ex) {
            throw mapRuleException(ex.getMessage());
        }
        UserRoleEntity assignment = userRoleRepository.findByUserIdAndRole_Code(targetUserId, roleCode)
                .orElseThrow(() -> new ApiProblemException(404, "ROLE_ASSIGNMENT_NOT_FOUND", "Role assignment not found."));
        userRoleRepository.delete(assignment);
        userAccountContract.incrementEligibilityVersion(targetUserId);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "rbac",
                targetUserId,
                "rbac.role_revoked",
                "{\"roleCode\":\"" + roleCode + "\"}",
                clock.instant()));
    }

    private ApiProblemException mapRuleException(String code) {
        return switch (code) {
            case "SELF_GRANT_FORBIDDEN", "SELF_REVOCATION_FORBIDDEN" ->
                    new ApiProblemException(403, code, "Administrators cannot modify their own roles.");
            case "LISTENER_ROLE_REQUIRES_APPROVAL_WORKFLOW" ->
                    new ApiProblemException(422, code, "Listener role must be granted through the listener approval workflow.");
            default -> new ApiProblemException(400, code, "A valid audit reason is required.");
        };
    }
}
