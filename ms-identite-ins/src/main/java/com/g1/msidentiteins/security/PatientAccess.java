package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * URL rules for patient tokens. A token whose only role is PATIENT belongs to a member of the public:
 * on the LOT 2/3 identity endpoints it may only see its own identity (the {@code ins} claim). Every
 * other authenticated caller (professionals, a person with PATIENT plus a professional role,
 * service tokens) keeps the plain "authenticated" rule these endpoints had before patients could log in.
 */
final class PatientAccess {

    private static final String PATIENT_AUTHORITY = PlatformRoles.AUTHORITY_PREFIX + Role.PATIENT.name();

    private PatientAccess() {
    }

    /** Any authenticated caller except a patient-only token (CNIE lookup, matching). */
    static AuthorizationManager<RequestAuthorizationContext> notPatientOnly() {
        return (authentication, context) -> {
            Authentication auth = authentication.get();
            return new AuthorizationDecision(isAuthenticated(auth) && !isPatientOnly(auth));
        };
    }

    /**
     * {@code /api/v1/ins/{ins}}: any authenticated caller; a patient-only token only for the INS in
     * its {@code ins} claim (case-insensitive).
     */
    static AuthorizationManager<RequestAuthorizationContext> ownInsForPatients(String prefix) {
        return (authentication, context) -> {
            Authentication auth = authentication.get();
            if (!isAuthenticated(auth)) {
                return new AuthorizationDecision(false);
            }
            if (!isPatientOnly(auth)) {
                return new AuthorizationDecision(true);
            }
            String path = context.getRequest().getRequestURI().substring(context.getRequest().getContextPath().length());
            String requested = path.startsWith(prefix) ? path.substring(prefix.length()) : "";
            Object ins = auth instanceof AbstractOAuth2TokenAuthenticationToken<?> token
                    ? token.getTokenAttributes().get(PlatformRoles.INS_CLAIM) : null;
            return new AuthorizationDecision(ins != null && !requested.isBlank()
                    && ins.toString().trim().toUpperCase(Locale.ROOT).equals(requested.trim().toUpperCase(Locale.ROOT)));
        };
    }

    /** The caller's only role is PATIENT. */
    static boolean isPatientOnly(Authentication auth) {
        Set<String> roles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(PlatformRoles.AUTHORITY_PREFIX))
                .collect(Collectors.toSet());
        return roles.equals(Set.of(PATIENT_AUTHORITY));
    }

    private static boolean isAuthenticated(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}
