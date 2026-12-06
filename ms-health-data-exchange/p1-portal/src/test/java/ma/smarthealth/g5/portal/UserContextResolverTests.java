package ma.smarthealth.g5.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import ma.smarthealth.g5.portal.security.UserContextResolver;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class UserContextResolverTests {
    private final UserContextResolver resolver = new UserContextResolver("oidc");

    @Test
    void mapsTheG1UidRolesAndActiveEstablishmentClaims() {
        var context = resolver.resolve(jwt(List.of("PHARMACIEN", "MEDECIN"),
                List.of("CHU-RABAT", "CHU-CASA"), "CHU-RABAT"), "CHU-RABAT", true);

        assertEquals("42", context.userId());
        assertEquals(List.of("PHARMACIEN", "MEDECIN"), context.roles());
        assertEquals("MEDECIN", context.role());
        assertEquals("CHU-RABAT", context.activeHospitalId());
    }

    @Test
    void rejectsAClientSelectedHospitalThatDiffersFromG1Token() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> resolver.resolve(jwt(List.of("MEDECIN"), List.of("CHU-RABAT", "CHU-CASA"),
                        "CHU-RABAT"), "CHU-CASA", true));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void requiresG1ToSetAnActiveHospitalWhenSeveralAreAssigned() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> resolver.resolve(jwt(List.of("MEDECIN"), List.of("CHU-RABAT", "CHU-CASA"),
                        null), null, true));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    private Jwt jwt(List<String> roles, List<String> hospitals, String activeHospital) {
        var builder = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("email-subject")
                .claim("uid", "42")
                .claim("roles", roles)
                .claim("etablissements", hospitals)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600));
        if (activeHospital != null) {
            builder.claim("etablissement_actif", activeHospital);
        }
        return builder.build();
    }
}
