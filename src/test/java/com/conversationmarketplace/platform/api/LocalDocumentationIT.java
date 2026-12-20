package com.conversationmarketplace.platform.api;

import com.conversationmarketplace.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalDocumentationIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Test void explicitLocalProfileExposesOpenApiAndSwagger() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Conversation Marketplace API"))
                .andExpect(jsonPath("$.info.version").value("v1"));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
    @Test void localProfileDoesNotOpenProductOrPaymentEndpoints() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/payment-orders")).andExpect(status().isUnauthorized());
    }
}
