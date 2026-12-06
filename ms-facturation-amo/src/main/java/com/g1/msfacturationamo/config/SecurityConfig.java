package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.security.PlatformJwtAuthenticationConverter;
import com.g1.msfacturationamo.web.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * Two stateless filter chains:
 * <ol>
 *     <li>public probes ({@code /health}, {@code /actuator/health}, {@code /actuator/info});</li>
 *     <li>the REST API ({@code /api/**}) as an OAuth2 resource server.</li>
 * </ol>
 * The pharmacy rule is route-specific on purpose: the shared {@code /fse/**} base (Member 1's
 * {@code /fse/consultation}, Member 6's liquidation) stays simply authenticated.
 * Authentication comes ONLY from the Bearer token; {@code X-Actor-*} headers are not trusted.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain healthSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/health", "/actuator/health", "/actuator/health/**", "/actuator/info")
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http
                .securityMatcher("/api/**")
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/amo/stats")
                        .access((authentication, context) -> new AuthorizationDecision(StatsAccess.allows(authentication.get())))
                        .requestMatchers(HttpMethod.POST, "/api/v1/fse/pharmacy")
                        .hasAnyRole("PHARMACIEN", "AGENT_AMO")
                        .requestMatchers("/api/v1/fse/**").authenticated()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new PlatformJwtAuthenticationConverter()))
                        .authenticationEntryPoint(jsonEntryPoint(objectMapper))
                        .accessDeniedHandler(jsonAccessDeniedHandler(objectMapper)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(jsonEntryPoint(objectMapper))
                        .accessDeniedHandler(jsonAccessDeniedHandler(objectMapper)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** 401: standard Bearer semantics (status + WWW-Authenticate: Bearer) plus a JSON body. */
    private static AuthenticationEntryPoint jsonEntryPoint(ObjectMapper objectMapper) {
        BearerTokenAuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();
        return (request, response, exception) -> {
            bearer.commence(request, response, exception);
            writeJson(response, objectMapper,
                    new ErrorResponse("UNAUTHENTICATED", "Authentication required (valid Bearer token)."));
        };
    }

    /** 403: standard Bearer semantics plus a JSON body. */
    private static AccessDeniedHandler jsonAccessDeniedHandler(ObjectMapper objectMapper) {
        BearerTokenAccessDeniedHandler bearer = new BearerTokenAccessDeniedHandler();
        return (request, response, exception) -> {
            bearer.handle(request, response, exception);
            writeJson(response, objectMapper,
                    new ErrorResponse("FORBIDDEN", "Access denied for this IAM role."));
        };
    }

    private static void writeJson(HttpServletResponse response, ObjectMapper objectMapper, ErrorResponse body)
            throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
