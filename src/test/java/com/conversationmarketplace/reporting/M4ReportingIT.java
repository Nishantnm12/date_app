package com.conversationmarketplace.reporting;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.reporting.contracts.ReportingContract;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M4ReportingIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired ReportingContract reportingContract;

    @Test
    void bilateralBlocksAndReportSchemaRejectRecordingFieldsAndCrossUserIdor() throws Exception {
        UUID userA = createActiveUser("+919866666601");
        UUID userB = createActiveUser("+919866666602");
        String jwtA = issueJwt(userA);
        String jwtB = issueJwt(userB);

        String catsJson = mvc.perform(get("/api/v1/report-categories")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String categoryId = objectMapper.readTree(catsJson).get(0).get("id").asText();

        // Recording attachment fields are rejected (no audio recording in reports)
        mvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectUserId\":\"" + userB + "\",\"categoryId\":\"" + categoryId + "\",\"description\":\"Solicited off-platform chat.\",\"recordingUrl\":\"https://evil/rec.mp3\"}"))
                .andExpect(status().isBadRequest());

        // Session participation is validated when sessionId is supplied
        UUID sessionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectUserId\":\"" + userB + "\",\"sessionId\":\"" + sessionId + "\",\"categoryId\":\"" + categoryId + "\",\"description\":\"Solicited off-platform chat.\"}"))
                .andExpect(status().isForbidden());

        reportingContract.recordSessionParticipant(sessionId, userA, "CUSTOMER");
        reportingContract.recordSessionParticipant(sessionId, userB, "LISTENER");

        String reportJson = mvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectUserId\":\"" + userB + "\",\"sessionId\":\"" + sessionId + "\",\"categoryId\":\"" + categoryId + "\",\"description\":\"Shared personal contact details during call.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        String reportId = objectMapper.readTree(reportJson).get("id").asText();

        // IDOR: User B cannot read User A's submitted report
        mvc.perform(get("/api/v1/me/reports/" + reportId)
                        .header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isNotFound());

        // Bilateral block: A blocks B -> both A->B and B->A are blocked; B cannot unblock A's block!
        mvc.perform(put("/api/v1/me/blocks/" + userB)
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        assertThat(reportingContract.isBlockedBetween(userA, userB)).isTrue();
        assertThat(reportingContract.isBlockedBetween(userB, userA)).isTrue();
        assertThat(reportingContract.findBlockedPartnerIds(userB)).contains(userA);

        mvc.perform(delete("/api/v1/me/blocks/" + userA)
                        .header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/me/blocks/" + userB)
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isNoContent());

        assertThat(reportingContract.isBlockedBetween(userA, userB)).isFalse();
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

    private String issueJwt(UUID userId) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
    }
}
