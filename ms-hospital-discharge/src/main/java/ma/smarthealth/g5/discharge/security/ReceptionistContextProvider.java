package ma.smarthealth.g5.discharge.security;

import jakarta.servlet.http.HttpServletRequest;
import ma.smarthealth.g5.discharge.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import java.util.List;

/** Resolves identity exclusively from an authenticated token, never from request headers. */
@Component
public class ReceptionistContextProvider {
    public ReceptionistContext resolve(HttpServletRequest request) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken token) || !token.isAuthenticated())
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise.");
        var jwt = token.getToken();
        Object uid = jwt.getClaim("uid"), roleClaim = jwt.getClaim("roles"), hospital = jwt.getClaim("etablissement_actif"), allowed = jwt.getClaim("etablissements");
        if (!(uid instanceof String user) || user.isBlank() || !(roleClaim instanceof List<?> roles) || !roles.contains("RECEPTIONNISTE")
                || !(hospital instanceof String active) || active.isBlank() || !(allowed instanceof List<?> hospitals) || !hospitals.contains(active))
            throw new ApiException(HttpStatus.FORBIDDEN, "ROLE_FORBIDDEN", "Rôle ou établissement non autorisé.");
        return new ReceptionistContext(user, null, List.of("RECEPTIONNISTE"), active, List.of(active));
    }
}
