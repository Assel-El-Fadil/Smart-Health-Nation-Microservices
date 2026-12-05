package com.g4.msmdpclinique.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g4.msmdpclinique.entity.AuditEvent;
import com.g4.msmdpclinique.fhir.mapper.EncounterMapper;
import com.g4.msmdpclinique.service.AuditEventService;
import com.g4.msmdpclinique.service.AuthenticatedUser;
import com.g4.msmdpclinique.web.ApiErrors;
import com.g4.msmdpclinique.web.ErrorCodes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies {@link PermissionMatrix} after authentication; a refusal is audited with outcome 4. For PATCH
 * this is the coarse check only: which change each role may make is decided by the update service.
 * Not a bean, so that Spring Boot does not also register it outside the security chain.
 */
public class PermissionMatrixFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(PermissionMatrixFilter.class);
    private static final Pattern PATIENT_REFERENCE = Pattern.compile("Patient/([A-Za-z0-9.-]{1,64})");
    private static final int MAX_INSPECTED_BYTES = 64 * 1024;

    /** Same path parsing as Spring MVC, so an encoded path cannot reach the controller unchecked. */
    private final RequestMatcher encounterCreate =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/fhir/v1/mdp/Encounter");
    private final RequestMatcher encounterPatch =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/fhir/v1/mdp/Encounter/{id}");

    private final AuditEventService audit;
    private final ObjectMapper objectMapper;

    public PermissionMatrixFilter(AuditEventService audit, ObjectMapper objectMapper) {
        this.audit = audit;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        boolean create = encounterCreate.matches(request);
        RequestMatcher.MatchResult patch = encounterPatch.matcher(request);
        if (!create && !patch.isMatch()) {
            filterChain.doFilter(request, response);
            return;
        }
        String refusal = create ? "Votre rôle ne permet pas de créer une consultation."
                : "Votre rôle ne permet pas de modifier une consultation.";
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token)) {
            deny(request, response, refusal);
            return;
        }
        AuthenticatedUser caller = AuthenticatedUser.from(token.getToken(), request.getRemoteAddr());
        Set<PermissionMatrix.Operation> operations = create
                ? EnumSet.of(PermissionMatrix.Operation.ENCOUNTER_CREATE)
                : EnumSet.of(PermissionMatrix.Operation.ENCOUNTER_ASSIGN_DOCTOR,
                        PermissionMatrix.Operation.ENCOUNTER_UPDATE);
        if (operations.stream()
                .anyMatch(operation -> PermissionMatrix.grantingRole(operation, caller.matrixRoles()).isPresent())) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            AuditEvent.EntityRef entity = create
                    ? new AuditEvent.EntityRef("Consultation", null, patientIdOf(request))
                    : new AuditEvent.EntityRef("Consultation",
                            EncounterMapper.idOrNull(patch.getVariables().get("id")), null);
            audit.record(create ? AuditEventService.ACTION_CREATE : AuditEventService.ACTION_UPDATE,
                    AuditEventService.OUTCOME_REFUSED, caller, caller.firstRole(), entity,
                    "encounter.write", "permission_denied");
        } catch (RuntimeException e) {
            log.error("Could not audit a refused Encounter write by {}", caller.identity(), e);
        }
        deny(request, response, refusal);
    }

    private void deny(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiErrors.of(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
                message, request));
    }

    /** Best effort, for the audit trail only. The refused body is never processed further. */
    private String patientIdOf(HttpServletRequest request) {
        try {
            byte[] body = request.getInputStream().readNBytes(MAX_INSPECTED_BYTES);
            String reference = objectMapper.readTree(body).path("subject").path("reference").asText("");
            Matcher matcher = PATIENT_REFERENCE.matcher(reference);
            return matcher.matches() ? matcher.group(1) : null;
        } catch (IOException e) {
            return null;
        }
    }
}
