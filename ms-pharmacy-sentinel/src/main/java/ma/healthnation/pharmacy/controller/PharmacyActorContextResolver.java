package ma.healthnation.pharmacy.controller;

import java.util.List;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ma.healthnation.pharmacy.config.DispensationSettings;

/** Resolves an authenticated pharmacist to the pharmacy mapping already used by dispensation. */
@Component
public class PharmacyActorContextResolver {
    private final DispensationSettings settings;

    public PharmacyActorContextResolver(DispensationSettings settings) {
        this.settings = settings;
    }

    public Actor resolve(Jwt jwt) {
        List<String> roles = jwt == null ? null : jwt.getClaimAsStringList("roles");
        String uid = jwt == null ? null : jwt.getClaimAsString("uid");
        String inpe = jwt == null ? null : jwt.getClaimAsString("inpe");
        if (roles == null || !roles.contains("PHARMACIEN") || uid == null || uid.isBlank()
                || inpe == null || inpe.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte pharmacien requis");
        }
        String office = settings.office(uid).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Pharmacien sans officine configurée"));
        return new Actor(uid, office, inpe);
    }

    public record Actor(String uid, String officeCode, String inpe) {}
}
