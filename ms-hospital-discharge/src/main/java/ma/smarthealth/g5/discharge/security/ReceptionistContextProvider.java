package ma.smarthealth.g5.discharge.security;

import jakarta.servlet.http.HttpServletRequest;
import ma.smarthealth.g5.discharge.exception.ApiException;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Resolves the authenticated receptionist context from gateway/JWT headers.
 * In local profile without an upstream gateway, falls back to a clearly marked local test receptionist.
 * Never trusts hospitalId or userId from request bodies.
 */
@Component
public class ReceptionistContextProvider {

    private final Environment environment;

    public ReceptionistContextProvider(Environment environment) {
        this.environment = environment;
    }

    public ReceptionistContext resolve(HttpServletRequest request) {
        String uid = headerOrNull(request, "X-User-Uid");
        String email = headerOrNull(request, "X-User-Email");
        String rolesHeader = headerOrNull(request, "X-User-Roles");
        String activeHospital = headerOrNull(request, "X-Active-Hospital");
        String authorizedHeader = headerOrNull(request, "X-Authorized-Hospitals");

        if (uid != null && activeHospital != null) {
            List<String> roles = rolesHeader == null
                ? List.of()
                : Arrays.stream(rolesHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
            List<String> authorized = authorizedHeader == null
                ? List.of(activeHospital)
                : Arrays.stream(authorizedHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();

            ReceptionistContext ctx = new ReceptionistContext(uid, email, roles, activeHospital, authorized);
            if (!ctx.isReceptionist()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ROLE_FORBIDDEN", "Rôle RECEPTIONNISTE requis.");
            }
            if (!ctx.canAccessHospital(activeHospital)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "HOSPITAL_FORBIDDEN", "Établissement actif non autorisé.");
            }
            return ctx;
        }

        boolean isLocalProfile = Arrays.asList(environment.getActiveProfiles()).contains("local")
            || environment.getActiveProfiles().length == 0;

        if (isLocalProfile) {
            return new ReceptionistContext(
                "REC-LOCAL-001",
                "reception.local@chu-tetouan.demo",
                List.of("RECEPTIONNISTE"),
                "CHU-TET-01",
                List.of("CHU-TET-01")
            );
        }

        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Contexte utilisateur G1 manquant.");
    }

    private String headerOrNull(HttpServletRequest request, String name) {
        if (request == null) {
            return null;
        }
        String value = request.getHeader(name);
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
