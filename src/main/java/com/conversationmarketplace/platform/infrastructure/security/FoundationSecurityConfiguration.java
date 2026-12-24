package com.conversationmarketplace.platform.infrastructure.security;

import com.conversationmarketplace.platform.api.ApiProblems;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class FoundationSecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectMapper mapper,
            Environment environment,
            BearerTokenAuthenticationFilter bearerFilter) throws Exception {
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(cache -> cache.disable())
                .csrf(csrf -> csrf.disable()) // Stateless Bearer API; browser staff BFF would add CSRF.
                .cors(Customizer.withDefaults())
                .formLogin(form -> form.disable()).httpBasic(basic -> basic.disable()).logout(logout -> logout.disable())
                .addFilterBefore(bearerFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health/liveness", "/actuator/health/readiness").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/policies", "/api/v1/policies/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/public/deletion-requests", "/api/v1/public/deletion-requests/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/otp/requests", "/api/v1/auth/otp/verifications", "/api/v1/auth/refresh").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/webhooks/kyc/**", "/api/v1/webhooks/payments/**", "/api/v1/webhooks/payouts/**", "/api/v1/webhooks/rtc/**").permitAll();
                    if (environment.acceptsProfiles(Profiles.of("local")) && !environment.acceptsProfiles(Profiles.of("prod"))) {
                        auth.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(401);
                            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                            mapper.writeValue(response.getOutputStream(), ApiProblems.create(HttpStatus.UNAUTHORIZED,
                                    "AUTHENTICATION_REQUIRED", "Authentication is required."));
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(403);
                            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                            mapper.writeValue(response.getOutputStream(), ApiProblems.create(HttpStatus.FORBIDDEN,
                                    "ACCESS_DENIED", "Access is denied."));
                        }));
        return http.build();
    }
}
