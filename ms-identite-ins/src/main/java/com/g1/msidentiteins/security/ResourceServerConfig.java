package com.g1.msidentiteins.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msidentiteins.web.ApiErrors;
import com.g1.msidentiteins.web.ErrorCodes;
import com.g1.msidentiteins.web.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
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

import static com.g1.msidentiteins.entity.Role.AGENT_AGENCE;
import static com.g1.msidentiteins.entity.Role.AGENT_AMO;
import static com.g1.msidentiteins.entity.Role.MEDECIN;
import static com.g1.msidentiteins.entity.Role.PATIENT;
import static com.g1.msidentiteins.entity.Role.PHARMACIEN;
import static com.g1.msidentiteins.entity.Role.RECEPTIONNISTE;

/**
 * Filter chain 2: this service's own REST API ({@code /api/**}) as a stateless OAuth2 resource
 * server. Tokens are validated by the {@link JwtConfig#jwtDecoder} bean (signature, exp/nbf,
 * issuer, audience) and converted by {@link ActorJwtAuthenticationConverter} (roles claim ->
 * {@code ROLE_*} authorities, principal = {@link ActorContext}).
 * <p>
 * Authentication comes ONLY from the Bearer token. Caller-supplied identity headers
 * ({@code X-Actor-*}) are not trusted.
 * <p>
 * Missing/invalid token: 401 + {@code WWW-Authenticate: Bearer}; insufficient role: 403. Both
 * with the JSON {@link ErrorResponse} body the LOT 3 API and UI use.
 */
@Configuration(proxyBeanMethods = false)
public class ResourceServerConfig {

    @Bean
    @Order(2)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http
                .securityMatcher("/api/**")
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/identite/stats")
                        .access((authentication, context) -> new AuthorizationDecision(StatsAccess.allows(authentication.get())))
                        // --- LOT 3 (identity vigilance, DGSN, consent) - role rules from PV n°2 ---
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/mock-dgsn/verify")
                        .hasAnyRole(names(RECEPTIONNISTE, MEDECIN, PHARMACIEN, AGENT_AMO, AGENT_AGENCE))
                        .requestMatchers(HttpMethod.POST, "/api/v1/ins/merge")
                        .hasAnyRole(names(RECEPTIONNISTE, AGENT_AMO, AGENT_AGENCE))
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/merge/history")
                        .hasAnyRole(names(RECEPTIONNISTE, AGENT_AMO, AGENT_AGENCE))
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/*/consent").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/ins/*/consent")
                        .hasAnyRole(names(PATIENT, RECEPTIONNISTE))
                        // --- identity lookups: a patient-only token sees its own identity only ---
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/ping").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/by-cnie/**").access(PatientAccess.notPatientOnly())
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/*").access(PatientAccess.ownInsForPatients("/api/v1/ins/"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/ins/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/ins/match").access(PatientAccess.notPatientOnly())
                        // --- everything else under /api: a valid token is required ---
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new ActorJwtAuthenticationConverter()))
                        .authenticationEntryPoint(jsonEntryPoint(objectMapper))
                        .accessDeniedHandler(jsonAccessDeniedHandler(objectMapper)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(jsonEntryPoint(objectMapper))
                        .accessDeniedHandler(jsonAccessDeniedHandler(objectMapper)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private static String[] names(Enum<?>... roles) {
        String[] names = new String[roles.length];
        for (int i = 0; i < roles.length; i++) {
            names[i] = roles[i].name();
        }
        return names;
    }

    /** 401: standard Bearer semantics (status + WWW-Authenticate) plus the uniform JSON error body. */
    private static AuthenticationEntryPoint jsonEntryPoint(ObjectMapper objectMapper) {
        BearerTokenAuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();
        return (request, response, exception) -> {
            bearer.commence(request, response, exception);
            writeJson(response, objectMapper, ApiErrors.of(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHENTICATED,
                    "Authentification requise (jeton Bearer valide).", request));
        };
    }

    /** 403: standard Bearer semantics plus the uniform JSON error body. */
    private static AccessDeniedHandler jsonAccessDeniedHandler(ObjectMapper objectMapper) {
        BearerTokenAccessDeniedHandler bearer = new BearerTokenAccessDeniedHandler();
        return (request, response, exception) -> {
            bearer.handle(request, response, exception);
            writeJson(response, objectMapper, ApiErrors.of(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
                    "Accès refusé pour ce rôle IAM.", request));
        };
    }

    private static void writeJson(HttpServletResponse response, ObjectMapper objectMapper, ErrorResponse body)
            throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
