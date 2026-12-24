package com.conversationmarketplace.identity;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.identity.contracts.OtpPurpose;
import com.conversationmarketplace.identity.contracts.SmsSender;
import com.conversationmarketplace.users.application.AccountDeletionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(M2UsersAndIdentityIT.OtpCaptureConfig.class)
class M2UsersAndIdentityIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired CapturingSmsSender smsSender;
    @Autowired AccountDeletionService deletionService;
    @Autowired JdbcTemplate jdbcTemplate;

    @TestConfiguration
    static class OtpCaptureConfig {
        @Bean
        @Primary
        CapturingSmsSender capturingSmsSender() {
            return new CapturingSmsSender();
        }
    }

    static class CapturingSmsSender implements SmsSender {
        final Map<String, String> lastCodes = new ConcurrentHashMap<>();

        @Override
        public void sendOtp(String normalizedE164Phone, String code, OtpPurpose purpose) {
            lastCodes.put(normalizedE164Phone, code);
        }
    }

    @Test
    void fullOnboardingRefreshReuseDetectionAndAccountDeletionLifecycle() throws Exception {
        String phone = "+919876543210";

        // 1. Request OTP + verify cooldown throttling
        var otpResp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String challengeId = objectMapper.readTree(otpResp.getResponse().getContentAsString()).get("challengeId").asText();
        String code = smsSender.lastCodes.get(phone);
        assertThat(code).matches("\\d{6}");

        mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("OTP_THROTTLED"));

        // 2. Wrong OTP increments attempts; right OTP succeeds once and cannot be reused
        mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"phone\":\"" + phone + "\",\"code\":\"000000\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_OTP"));

        var verifyResp = mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"phone\":\"" + phone + "\",\"code\":\"" + code + "\",\"deviceRef\":\"pixel-9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("ONBOARDING"))
                .andReturn();
        JsonNode tokens = objectMapper.readTree(verifyResp.getResponse().getContentAsString());
        String onboardingAccess = tokens.get("accessToken").asText();
        String refresh1 = tokens.get("refreshToken").asText();

        mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"phone\":\"" + phone + "\",\"code\":\"" + code + "\"}"))
                .andExpect(status().isUnauthorized());

        // 3. Policies public endpoint + onboarding adult attestation & consents
        mvc.perform(get("/api/v1/policies")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/policies/TERMS/1.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("TERMS"));

        mvc.perform(post("/api/v1/onboarding/completion")
                        .header("Authorization", "Bearer " + onboardingAccess))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ONBOARDING_INCOMPLETE"));

        mvc.perform(post("/api/v1/onboarding/age-attestations")
                        .header("Authorization", "Bearer " + onboardingAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmedAdult\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adultStatus").value("ATTESTED"));

        mvc.perform(post("/api/v1/onboarding/consents")
                        .header("Authorization", "Bearer " + onboardingAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consents\":[{\"kind\":\"TERMS\",\"version\":\"1.0\"},{\"kind\":\"PRIVACY\",\"version\":\"1.0\"},{\"kind\":\"COMMUNITY_GUIDELINES\",\"version\":\"1.0\"}]}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/onboarding/completion")
                        .header("Authorization", "Bearer " + onboardingAccess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountState").value("ACTIVE"));

        // Old onboarding token is immediately rejected because eligibilityVersion incremented
        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + onboardingAccess))
                .andExpect(status().isUnauthorized());

        // 4. Refresh issues MARKETPLACE token and rotates refresh token
        var refreshResp = mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MARKETPLACE"))
                .andReturn();
        JsonNode rotated = objectMapper.readTree(refreshResp.getResponse().getContentAsString());
        String marketplaceAccess = rotated.get("accessToken").asText();
        String refresh2 = rotated.get("refreshToken").asText();

        // /me never leaks phone number (FR-ACC-004)
        var meResp = mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + marketplaceAccess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountState").value("ACTIVE"))
                .andReturn();
        assertThat(meResp.getResponse().getContentAsString()).doesNotContain(phone).doesNotContain("9876543210");

        mvc.perform(get("/api/v1/me/consents")
                        .header("Authorization", "Bearer " + marketplaceAccess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mvc.perform(post("/api/v1/me/consents")
                        .header("Authorization", "Bearer " + marketplaceAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\":\"TERMS\",\"version\":\"1.0\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/v1/me/profile")
                        .header("Authorization", "Bearer " + marketplaceAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Aarav\",\"locale\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Aarav"));

        mvc.perform(get("/api/v1/me/auth-sessions")
                        .header("Authorization", "Bearer " + marketplaceAccess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].deviceRef").value("pixel-9"));

        // 5. Reusing refresh1 revokes family & session -> refresh2 also fails!
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSE_DETECTED"));

        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh2 + "\"}"))
                .andExpect(status().isUnauthorized());

        // Current access token is also rejected because auth_session was revoked
        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + marketplaceAccess))
                .andExpect(status().isUnauthorized());

        // 6. Public deletion request anti-enumeration for unknown phone + throttling + ownership verification
        mvc.perform(post("/api/v1/public/deletion-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+919999999999\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mvc.perform(post("/api/v1/public/deletion-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+919999999999\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("DELETION_THROTTLED"));

        String opaqueToken = deletionService.requestPublicDeletion(phone).orElseThrow();
        mvc.perform(post("/api/v1/public/deletion-requests/" + opaqueToken + "/ownership-verification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void underageAttestationIsRejectedAndCannotCompleteOnboarding() throws Exception {
        String phone = "+919876543211";
        var otpResp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String challengeId = objectMapper.readTree(otpResp.getResponse().getContentAsString()).get("challengeId").asText();
        String code = smsSender.lastCodes.get(phone);

        var verifyResp = mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"phone\":\"" + phone + "\",\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String access = objectMapper.readTree(verifyResp.getResponse().getContentAsString()).get("accessToken").asText();

        mvc.perform(post("/api/v1/onboarding/age-attestations")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmedAdult\":false}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ADULT_ELIGIBILITY_REQUIRED"));

        // REJECTED adult status is persisted so flipping to true is blocked
        mvc.perform(post("/api/v1/onboarding/age-attestations")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmedAdult\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ONBOARDING_STATE_INVALID"));

        mvc.perform(post("/api/v1/onboarding/completion")
                        .header("Authorization", "Bearer " + access))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void otpExpiryAttemptsPurposeBindingLogoutIdorAndInAppDeletionRevokeSessions() throws Exception {
        // 1. OTP expiry & max attempts & purpose binding
        String expiryPhone = "+919876543220";
        var expOtp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + expiryPhone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String expChallengeId = objectMapper.readTree(expOtp.getResponse().getContentAsString()).get("challengeId").asText();
        String expCode = smsSender.lastCodes.get(expiryPhone);
        jdbcTemplate.update("UPDATE platform.otp_challenges SET expires_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(60)), UUID.fromString(expChallengeId));
        mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + expChallengeId + "\",\"phone\":\"" + expiryPhone + "\",\"code\":\"" + expCode + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("OTP_EXPIRED"));

        String maxAttemptsPhone = "+919876543221";
        var maxOtp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + maxAttemptsPhone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String maxChallengeId = objectMapper.readTree(maxOtp.getResponse().getContentAsString()).get("challengeId").asText();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/otp/verifications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"challengeId\":\"" + maxChallengeId + "\",\"phone\":\"" + maxAttemptsPhone + "\",\"code\":\"000000\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + maxChallengeId + "\",\"phone\":\"" + maxAttemptsPhone + "\",\"code\":\"000000\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("OTP_ATTEMPTS_EXCEEDED"));

        String purposePhone = "+919876543222";
        var delOtp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + purposePhone + "\",\"purpose\":\"DELETION_VERIFY\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String delChallengeId = objectMapper.readTree(delOtp.getResponse().getContentAsString()).get("challengeId").asText();
        String delCode = smsSender.lastCodes.get(purposePhone);
        mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + delChallengeId + "\",\"phone\":\"" + purposePhone + "\",\"code\":\"" + delCode + "\"}"))
                .andExpect(status().isUnauthorized());

        // 2. Logout, logout-all, IDOR on auth-sessions and deletion-requests, and in-app deletion revoking sessions
        String userAPhone = "+919876543223";
        String userBPhone = "+919876543224";
        JsonNode userATokens = signInActiveUser(userAPhone, "device-a1");
        JsonNode userBTokens = signInActiveUser(userBPhone, "device-b1");
        String userAAccess = userATokens.get("accessToken").asText();
        String userARefresh = userATokens.get("refreshToken").asText();
        String userASessionId = userATokens.get("authSessionId").asText();
        String userBAccess = userBTokens.get("accessToken").asText();

        // IDOR: User B cannot revoke User A's session
        mvc.perform(delete("/api/v1/me/auth-sessions/" + userASessionId)
                        .header("Authorization", "Bearer " + userBAccess))
                .andExpect(status().isNotFound());

        // Logout User A's current session -> access and refresh immediately fail
        mvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + userAAccess))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + userAAccess))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + userARefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // User B requests in-app deletion -> active sessions & refresh tokens immediately revoked
        String userBRefresh = userBTokens.get("refreshToken").asText();
        var delReq = mvc.perform(post("/api/v1/me/deletion-requests")
                        .header("Authorization", "Bearer " + userBAccess))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andReturn();
        String deletionRequestId = objectMapper.readTree(delReq.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + userBAccess))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + userBRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        Integer activeSessions = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM platform.auth_sessions WHERE id = ? AND revoked_at IS NULL",
                Integer.class, UUID.fromString(userBTokens.get("authSessionId").asText()));
        assertThat(activeSessions).isZero();

        // IDOR check: another user cannot read User B's deletion request
        String userCPhone = "+919876543225";
        JsonNode userCTokens = signInActiveUser(userCPhone, "device-c1");
        String userCAccess = userCTokens.get("accessToken").asText();
        mvc.perform(get("/api/v1/me/deletion-requests/" + deletionRequestId)
                        .header("Authorization", "Bearer " + userCAccess))
                .andExpect(status().isNotFound());

        // logout-all revokes all sessions
        mvc.perform(post("/api/v1/auth/logout-all")
                        .header("Authorization", "Bearer " + userCAccess))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + userCAccess))
                .andExpect(status().isUnauthorized());
    }

    private JsonNode signInActiveUser(String phone, String deviceRef) throws Exception {
        var otpResp = mvc.perform(post("/api/v1/auth/otp/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"purpose\":\"LOGIN\"}"))
                .andExpect(status().isAccepted())
                .andReturn();
        String challengeId = objectMapper.readTree(otpResp.getResponse().getContentAsString()).get("challengeId").asText();
        String code = smsSender.lastCodes.get(phone);
        var verifyResp = mvc.perform(post("/api/v1/auth/otp/verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"phone\":\"" + phone + "\",\"code\":\"" + code + "\",\"deviceRef\":\"" + deviceRef + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String access = objectMapper.readTree(verifyResp.getResponse().getContentAsString()).get("accessToken").asText();
        String refresh = objectMapper.readTree(verifyResp.getResponse().getContentAsString()).get("refreshToken").asText();

        mvc.perform(post("/api/v1/onboarding/age-attestations")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmedAdult\":true}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/onboarding/consents")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consents\":[{\"kind\":\"TERMS\",\"version\":\"1.0\"},{\"kind\":\"PRIVACY\",\"version\":\"1.0\"},{\"kind\":\"COMMUNITY_GUIDELINES\",\"version\":\"1.0\"}]}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/onboarding/completion")
                        .header("Authorization", "Bearer " + access))
                .andExpect(status().isOk());

        var rotated = mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(rotated.getResponse().getContentAsString());
    }
}
