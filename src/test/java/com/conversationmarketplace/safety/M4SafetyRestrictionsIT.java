package com.conversationmarketplace.safety;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M4SafetyRestrictionsIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired RbacService rbacService;
    @Autowired SafetyContract safetyContract;

    @Test
    void warningTemporaryCallAndAccountSuspensionLifecyclesAndSessionRevocation() throws Exception {
        UUID moderatorId = createActiveUser("+919877777701");
        UUID targetId = createActiveUser("+919877777702");
        UUID bannedId = createActiveUser("+919877777703");
        rbacService.grantRole(null, moderatorId, "MODERATOR", "Safety enforcement");

        String modJwt = issueJwt(moderatorId, AuthenticatedPrincipal.SCOPE_STAFF, true);
        String targetJwt = issueJwt(targetId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String customerJwt = issueJwt(bannedId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);

        // Non-moderator cannot apply restriction
        mvc.perform(post("/api/v1/admin/users/" + targetId + "/restriction-actions")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"WARNING\",\"reason\":\"Unauthorized\"}"))
                .andExpect(status().isForbidden());

        // WARNING does not block calling
        mvc.perform(post("/api/v1/admin/users/" + targetId + "/restriction-actions")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"WARNING\",\"reason\":\"Mild boundary reminder\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scope").value("WARNING"));
        assertThat(safetyContract.isRestrictedFromCalling(targetId, Instant.now())).isFalse();

        // CALL_SUSPENSION blocks calling & can be lifted
        String callSuspJson = mvc.perform(post("/api/v1/admin/users/" + targetId + "/restriction-actions")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"CALL_SUSPENSION\",\"reason\":\"Pending investigation\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String callSuspId = objectMapper.readTree(callSuspJson).get("id").asText();
        assertThat(safetyContract.isRestrictedFromCalling(targetId, Instant.now())).isTrue();

        mvc.perform(post("/api/v1/admin/restrictions/" + callSuspId + "/lift")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Investigation cleared\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIFTED"));
        assertThat(safetyContract.isRestrictedFromCalling(targetId, Instant.now())).isFalse();

        // ACCOUNT_SUSPENSION suspends account and immediately revokes JWT/session
        mvc.perform(post("/api/v1/admin/users/" + targetId + "/restriction-actions")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"ACCOUNT_SUSPENSION\",\"reason\":\"Repeated abuse\"}"))
                .andExpect(status().isCreated());
        assertThat(userAccountService.findById(targetId).orElseThrow().accountState()).isEqualTo(AccountState.SUSPENDED);
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + targetJwt))
                .andExpect(status().isUnauthorized());

        // PERMANENT_BAN suspends account and rejects ordinary /lift (requires appeal)
        String banJson = mvc.perform(post("/api/v1/admin/users/" + bannedId + "/restriction-actions")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"PERMANENT_BAN\",\"reason\":\"Severe safety violation\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String banId = objectMapper.readTree(banJson).get("id").asText();
        mvc.perform(post("/api/v1/admin/restrictions/" + banId + "/lift")
                        .header("Authorization", "Bearer " + modJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Bypass appeal\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERMANENT_BAN_REQUIRES_APPEAL"));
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

    private String issueJwt(UUID userId, String scope, boolean mfaVerified) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(), scope, mfaVerified);
    }
}
