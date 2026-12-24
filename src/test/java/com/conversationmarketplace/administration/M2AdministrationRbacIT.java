package com.conversationmarketplace.administration;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.identity.application.IdentityViews;
import com.conversationmarketplace.identity.application.MfaService;
import com.conversationmarketplace.identity.domain.TotpVerifier;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M2AdministrationRbacIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired RbacService rbacService;
    @Autowired MfaService mfaService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void staffMfaStepUpRoleMatrixAndNoSelfElevation() throws Exception {
        UUID superAdminId = createActiveUser("+919811111101");
        UUID targetUserId = createActiveUser("+919811111102");
        UUID regularCustomerId = createActiveUser("+919811111103");

        // Break-glass bootstrap assignment in test setup
        rbacService.grantRole(null, superAdminId, "SUPER_ADMIN", "Initial test bootstrap");
        var refreshedAdmin = userAccountService.findById(superAdminId).orElseThrow();
        var adminSession = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), superAdminId, "admin-browser", refreshedAdmin.eligibilityVersion(), Instant.now()));

        String nonMfaAdminJwt = jwtCodec.issueAccessToken(
                superAdminId, adminSession.getId(), refreshedAdmin.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);

        // Non-MFA staff token is rejected on admin endpoints
        mvc.perform(get("/api/v1/admin/roles")
                        .header("Authorization", "Bearer " + nonMfaAdminJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));

        // Customer without rbac.manage is rejected with ACCESS_DENIED
        var customer = userAccountService.findById(regularCustomerId).orElseThrow();
        var customerSession = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), regularCustomerId, "mobile", customer.eligibilityVersion(), Instant.now()));
        String customerJwt = jwtCodec.issueAccessToken(
                regularCustomerId, customerSession.getId(), customer.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        mvc.perform(get("/api/v1/admin/roles")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Enroll and verify TOTP MFA for superAdmin
        IdentityViews.MfaEnrollmentView enrollment = mfaService.enrollTotp(superAdminId, "yubikey-totp");
        String totpCode = TotpVerifier.generateForStep(
                TotpVerifier.decodeBase32(enrollment.base32Secret()), Instant.now().getEpochSecond() / 30L);
        mfaService.confirmEnrollment(superAdminId, enrollment.credentialId(), totpCode);

        var challengeResp = mvc.perform(post("/api/v1/admin/auth/mfa/challenges")
                        .header("Authorization", "Bearer " + nonMfaAdminJwt))
                .andExpect(status().isCreated())
                .andReturn();
        String challengeId = objectMapper.readTree(challengeResp.getResponse().getContentAsString()).get("challengeId").asText();

        var mfaVerifyResp = mvc.perform(post("/api/v1/admin/auth/mfa/verifications")
                        .header("Authorization", "Bearer " + nonMfaAdminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"code\":\"" + totpCode + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaVerified").value(true))
                .andReturn();
        String staffMfaJwt = objectMapper.readTree(mfaVerifyResp.getResponse().getContentAsString()).get("accessToken").asText();

        // Step-up MFA token can list roles, grant MODERATOR, and search users by phone
        mvc.perform(get("/api/v1/admin/roles")
                        .header("Authorization", "Bearer " + staffMfaJwt))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/users/" + targetUserId + "/role-grants")
                        .header("Authorization", "Bearer " + staffMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"MODERATOR\",\"reason\":\"Staff onboarding\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleCode").value("MODERATOR"));

        // Self-grant and generic LISTENER grant are rejected
        mvc.perform(post("/api/v1/admin/users/" + superAdminId + "/role-grants")
                        .header("Authorization", "Bearer " + staffMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"FINANCE_OPERATOR\",\"reason\":\"Self promote\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_GRANT_FORBIDDEN"));

        mvc.perform(post("/api/v1/admin/users/" + targetUserId + "/role-grants")
                        .header("Authorization", "Bearer " + staffMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"LISTENER\",\"reason\":\"Bypass\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LISTENER_ROLE_REQUIRES_APPROVAL_WORKFLOW"));

        mvc.perform(get("/api/v1/admin/users")
                        .param("phone", "+919811111102")
                        .header("Authorization", "Bearer " + staffMfaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(targetUserId.toString()));

        // Phone search appends immutable outbox audit event without raw phone
        Integer phoneAuditCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM platform.outbox_events WHERE event_type = 'admin.user_phone_searched' AND aggregate_id = ?",
                Integer.class, superAdminId);
        assertThat(phoneAuditCount).isEqualTo(1);

        mvc.perform(get("/api/v1/admin/permissions")
                        .header("Authorization", "Bearer " + staffMfaJwt))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/admin/users/" + targetUserId)
                        .header("Authorization", "Bearer " + staffMfaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(targetUserId.toString()));

        // MODERATOR with MFA can read users without phone, cannot search phone or manage RBAC
        String modMfaJwt = issueStaffMfaToken(targetUserId);
        mvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + modMfaJwt))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users")
                        .param("phone", "+919811111103")
                        .header("Authorization", "Bearer " + modMfaJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PHONE_SEARCH_FORBIDDEN"));
        mvc.perform(get("/api/v1/admin/roles")
                        .header("Authorization", "Bearer " + modMfaJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // MFA challenge brute-force max attempts (before revoking MODERATOR)
        var modChallengeResp = mvc.perform(post("/api/v1/admin/auth/mfa/challenges")
                        .header("Authorization", "Bearer " + modMfaJwt))
                .andExpect(status().isCreated())
                .andReturn();
        String modChallengeId = objectMapper.readTree(modChallengeResp.getResponse().getContentAsString()).get("challengeId").asText();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/admin/auth/mfa/verifications")
                            .header("Authorization", "Bearer " + modMfaJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"challengeId\":\"" + modChallengeId + "\",\"code\":\"000000\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/admin/auth/mfa/verifications")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + modChallengeId + "\",\"code\":\"000000\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("MFA_ATTEMPTS_EXCEEDED"));

        // Self-revocation forbidden; superAdmin revoking targetUserId MODERATOR succeeds
        mvc.perform(post("/api/v1/admin/users/" + superAdminId + "/role-revocations")
                        .header("Authorization", "Bearer " + staffMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"SUPER_ADMIN\",\"reason\":\"Self revoke\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_REVOCATION_FORBIDDEN"));

        mvc.perform(post("/api/v1/admin/users/" + targetUserId + "/role-revocations")
                        .header("Authorization", "Bearer " + staffMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"MODERATOR\",\"reason\":\"Offboard\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/api/v1/admin/me/mfa/enrollments/" + enrollment.credentialId())
                        .header("Authorization", "Bearer " + staffMfaJwt))
                .andExpect(status().isNoContent());
    }

    private String issueStaffMfaToken(UUID staffUserId) throws Exception {
        var user = userAccountService.findById(staffUserId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), staffUserId, "staff-browser", user.eligibilityVersion(), Instant.now()));
        String baseJwt = jwtCodec.issueAccessToken(
                staffUserId, session.getId(), user.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        var enrollment = mfaService.enrollTotp(staffUserId, "staff-totp");
        String code = TotpVerifier.generateForStep(
                TotpVerifier.decodeBase32(enrollment.base32Secret()), Instant.now().getEpochSecond() / 30L);
        mfaService.confirmEnrollment(staffUserId, enrollment.credentialId(), code);
        var ch = mvc.perform(post("/api/v1/admin/auth/mfa/challenges")
                        .header("Authorization", "Bearer " + baseJwt))
                .andExpect(status().isCreated())
                .andReturn();
        String chId = objectMapper.readTree(ch.getResponse().getContentAsString()).get("challengeId").asText();
        var ver = mvc.perform(post("/api/v1/admin/auth/mfa/verifications")
                        .header("Authorization", "Bearer " + baseJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + chId + "\",\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(ver.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private UUID createActiveUser(String phone) {
        var user = userAccountService.findOrCreateOnboardingUser(phone);
        onboardingService.attestAdult(user.id(), true);
        onboardingService.acceptConsents(user.id(), List.of(
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.TERMS, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.PRIVACY, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.COMMUNITY_GUIDELINES, "1.0")));
        onboardingService.completeOnboarding(user.id());
        return user.id();
    }
}
