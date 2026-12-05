package ma.smarthealth.g5.portal.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class UserContextResolver {
    public UserContext resolve(Jwt jwt, String requestedHospitalId, boolean requireActiveHospital) {
        String userId = jwt.getSubject();
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token user identifier is missing");
        }

        String role = readRole(jwt);
        List<String> hospitalIds = readHospitalIds(jwt);
        String activeHospitalId = requestedHospitalId;

        if (requireActiveHospital && (activeHospitalId == null || activeHospitalId.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an authorized active hospital");
        }
        if (activeHospitalId != null && !hospitalIds.contains(activeHospitalId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hospital is not assigned to this user");
        }

        return new UserContext(
                userId,
                firstNonBlank(jwt.getClaimAsString("inpe"), jwt.getClaimAsString("professional_id")),
                jwt.getClaimAsString("name") == null ? userId : jwt.getClaimAsString("name"),
                role,
                hospitalIds,
                activeHospitalId,
                jwt.getTokenValue());
    }

    private String firstNonBlank(String preferred, String alternate) {
        return preferred != null && !preferred.isBlank() ? preferred : alternate;
    }

    private String readRole(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        if (role != null) {
            role = role.toUpperCase();
            role = role.startsWith("ROLE_") ? role.substring(5) : role;
        }
        if ("MEDECIN".equals(role) || "RECEPTIONNISTE".equals(role)) {
            return role;
        }
        Object roleList = jwt.getClaim("roles");
        if (roleList instanceof Collection<?> roles) {
            if (roles.contains("MEDECIN")) {
                return "MEDECIN";
            }
            if (roles.contains("RECEPTIONNISTE")) {
                return "RECEPTIONNISTE";
            }
        }
        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> realm && realm.get("roles") instanceof Collection<?> roles) {
            if (roles.contains("MEDECIN")) {
                return "MEDECIN";
            }
            if (roles.contains("RECEPTIONNISTE")) {
                return "RECEPTIONNISTE";
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token does not contain a supported G5 role");
    }

    private List<String> readHospitalIds(Jwt jwt) {
        Object hospitals = jwt.getClaim("hospital_ids");
        if (hospitals == null) {
            hospitals = jwt.getClaim("hospitals");
        }
        if (!(hospitals instanceof Collection<?> values)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token does not contain assigned hospitals");
        }
        return values.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }
}
