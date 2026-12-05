package ma.smarthealth.g5.discharge.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import java.util.List;

/** Reads only the validated G1 token; missing or inconsistent claims fail closed. */
@Component
public class JwtCurrentUserProvider implements CurrentUserProvider {
    @Override public CurrentUserContext requireDoctor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            throw new InsufficientAuthenticationException("Authentication required.");
        }
        Jwt jwt = token.getToken();
        Object roles = jwt.getClaim("roles");
        Object hospitals = jwt.getClaim("etablissements");
        String user = claim(jwt, "uid", 100);
        String doctor = claim(jwt, "inpe", 64);
        String hospital = claim(jwt, "etablissement_actif", 64);
        if (!(roles instanceof List<?> roleList) || !roleList.contains("MEDECIN") ||
                user == null || doctor == null || hospital == null ||
                !(hospitals instanceof List<?> hospitalList) || !hospitalList.contains(hospital)) {
            throw new AccessDeniedException("Access denied.");
        }
        return new CurrentUserContext(user, doctor, hospital);
    }

    private static String claim(Jwt jwt, String name, int maxLength) {
        Object value = jwt.getClaim(name);
        if (!(value instanceof String text) || text.isBlank() || text.length() > maxLength || !text.equals(text.trim())) return null;
        return text;
    }
}
