package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.ROLE;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Extracts {@link ActorContext} from a Bearer HS256 JWT (central G1 IAM per PV n°2)
 * or, in dev/gateway-forwarded mode, from {@code X-Actor-*} headers.
 */
@Component
public class JwtOrHeaderAuthenticationFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final String jwtSecret;
    private final boolean allowHeaderAuth;

    public JwtOrHeaderAuthenticationFilter(
            ObjectMapper objectMapper,
            @Value("${app.security.jwt-secret:change-me-in-production}") String jwtSecret,
            @Value("${app.security.allow-header-auth:true}") boolean allowHeaderAuth) {
        this.objectMapper = objectMapper;
        this.jwtSecret = jwtSecret;
        this.allowHeaderAuth = allowHeaderAuth;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        resolveActor(request).ifPresent(actor -> {
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + actor.role().name()));
            var auth = new UsernamePasswordAuthenticationToken(actor, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(auth);
        });

        filterChain.doFilter(request, response);
    }

    private Optional<ActorContext> resolveActor(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            return parseHs256Jwt(token);
        }
        if (allowHeaderAuth) {
            return parseHeaders(request);
        }
        return Optional.empty();
    }

    private Optional<ActorContext> parseHeaders(HttpServletRequest request) {
        String rawRole = request.getHeader("X-Actor-Role");
        if (rawRole == null || rawRole.isBlank()) {
            return Optional.empty();
        }
        ROLE role = parseRole(rawRole).orElse(null);
        if (role == null) {
            return Optional.empty();
        }
        String actorId = request.getHeader("X-Actor-Id");
        String actorIns = request.getHeader("X-Actor-Ins");
        return Optional.of(new ActorContext(role, actorId, actorIns));
    }

    private Optional<ActorContext> parseHs256Jwt(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expectedSig = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
            byte[] actualSig = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return Optional.empty();
            }

            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            JsonNode claims = objectMapper.readTree(payloadJson);

            if (claims.has("exp") && claims.get("exp").asLong() < Instant.now().getEpochSecond()) {
                return Optional.empty();
            }

            ROLE role = extractRole(claims).orElse(null);
            if (role == null) {
                return Optional.empty();
            }
            String sub = claims.hasNonNull("sub") ? claims.get("sub").asString() : null;
            String ins = claims.hasNonNull("ins") ? claims.get("ins").asString() : null;
            return Optional.of(new ActorContext(role, sub, ins));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private Optional<ROLE> extractRole(JsonNode claims) {
        if (claims.hasNonNull("role")) {
            return parseRole(claims.get("role").asString());
        }
        if (claims.has("roles") && claims.get("roles").isArray()) {
            for (JsonNode node : claims.get("roles")) {
                Optional<ROLE> parsed = parseRole(node.asString());
                if (parsed.isPresent()) {
                    return parsed;
                }
            }
        }
        return Optional.empty();
    }

    private Optional<ROLE> parseRole(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring(5);
        }
        try {
            return Optional.of(ROLE.valueOf(normalized));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
