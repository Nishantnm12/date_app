package com.conversationmarketplace.verification;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.verification.contracts.VerificationContract;
import com.conversationmarketplace.verification.infrastructure.LocalDevKycProviderAdapter;
import com.fasterxml.jackson.databind.JsonNode;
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
class M3VerificationIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired LocalDevKycProviderAdapter devKycAdapter;
    @Autowired VerificationContract verificationContract;
    @Autowired RbacService rbacService;
    @Autowired ListenerApplicationService applicationService;
    @Autowired CatalogContract catalogContract;

    @Test
    void hostedVerificationWebhookValidationExpiryAndIdorProtection() throws Exception {
        UUID applicantId = createActiveUser("+919833333301");
        UUID otherUserId = createActiveUser("+919833333302");
        UUID modUserId = createActiveUser("+919833333303");
        rbacService.grantRole(null, modUserId, "MODERATOR", "Review verification");

        String applicantJwt = issueJwt(applicantId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String otherJwt = issueJwt(otherUserId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String modJwt = issueJwt(modUserId, AuthenticatedPrincipal.SCOPE_STAFF, true);
        UUID appId = createDraftApplication(applicantId);

        // Unknown raw KYC document fields are rejected by strict DTO validation
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/verification-requests")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"dev-kyc\",\"aadhaarNumber\":\"1234\"}"))
                .andExpect(status().isBadRequest());

        String initJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/verification-requests")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        JsonNode initNode = objectMapper.readTree(initJson);
        String providerRef = initNode.get("providerReference").asText();

        // IDOR: another user cannot read applicant verification
        mvc.perform(get("/api/v1/me/listener-applications/" + appId + "/verification")
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isNotFound());

        // Bad webhook signature is rejected without mutating state
        String verifiedBody = "{\"providerReference\":\"" + providerRef + "\",\"status\":\"VERIFIED\",\"ageOver18\":true,\"expiresAt\":\"" + Instant.now().plusSeconds(3600) + "\"}";
        mvc.perform(post("/api/v1/webhooks/kyc/dev-kyc")
                        .header("X-Kyc-Signature", "forged-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifiedBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

        assertThat(verificationContract.isApplicationVerified(appId, Instant.now())).isFalse();

        // Valid webhook verifies applicant
        mvc.perform(post("/api/v1/webhooks/kyc/dev-kyc")
                        .header("X-Kyc-Signature", devKycAdapter.sign(verifiedBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifiedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.ageOver18").value(true));

        assertThat(verificationContract.isApplicationVerified(appId, Instant.now())).isTrue();

        // Reviewer with verification.read + MFA can inspect minimal status
        mvc.perform(get("/api/v1/admin/listener-applications/" + appId + "/verification")
                        .header("Authorization", "Bearer " + modJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerReference").value(providerRef));

        // Expired verification is treated as EXPIRED and invalid
        String expiredBody = "{\"providerReference\":\"" + providerRef + "\",\"status\":\"VERIFIED\",\"ageOver18\":true,\"expiresAt\":\"" + Instant.now().minusSeconds(60) + "\"}";
        mvc.perform(post("/api/v1/webhooks/kyc/dev-kyc")
                        .header("X-Kyc-Signature", devKycAdapter.sign(expiredBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expiredBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));

        assertThat(verificationContract.isApplicationVerified(appId, Instant.now())).isFalse();

        // Failed verification is rejected
        String failedBody = "{\"providerReference\":\"" + providerRef + "\",\"status\":\"FAILED\",\"ageOver18\":false,\"reasonCode\":\"DOC_UNREADABLE\"}";
        mvc.perform(post("/api/v1/webhooks/kyc/dev-kyc")
                        .header("X-Kyc-Signature", devKycAdapter.sign(failedBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(failedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.reasonCode").value("DOC_UNREADABLE"));

        assertThat(verificationContract.isApplicationVerified(appId, Instant.now())).isFalse();
    }

    private UUID createDraftApplication(UUID userId) {
        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();
        return applicationService.createOrGetOpenApplication(
                userId, 24, "ListenerOne", "Supportive peer listener.", avatarId, "Weekdays 6-9pm",
                List.of(langId), List.of(), List.of(intentId), List.of(styleId), List.of()).id();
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
