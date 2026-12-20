package com.conversationmarketplace.platform.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OpenApiConfiguration {
    @Bean
    OpenAPI marketplaceOpenApi() {
        return new OpenAPI().info(new Info().title("Conversation Marketplace API").version("v1")
                .description("Backend foundation. Product/authentication/payment APIs are not implemented yet. Errors use application/problem+json with code and traceId."));
    }
}
