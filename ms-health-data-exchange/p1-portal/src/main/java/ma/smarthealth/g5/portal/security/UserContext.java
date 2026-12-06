package ma.smarthealth.g5.portal.security;

import java.util.List;

public record UserContext(
        String userId,
        String professionalId,
        String displayName,
        String role,
        List<String> roles,
        List<String> hospitalIds,
        String activeHospitalId,
        String accessToken) {
}
