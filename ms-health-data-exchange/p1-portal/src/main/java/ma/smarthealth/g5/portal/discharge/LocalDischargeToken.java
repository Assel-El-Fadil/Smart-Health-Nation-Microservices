package ma.smarthealth.g5.portal.discharge;

import java.time.Instant;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

/** Rebinds an already validated local session to its authorized active hospital. */
@Component
@Profile("local & !mysql & !prod & !production")
@ConditionalOnProperty(name="app.auth.mode", havingValue="mock")
public class LocalDischargeToken {
    private final JwtEncoder encoder;
    public LocalDischargeToken(JwtEncoder encoder) { this.encoder=encoder; }
    public String forUser(UserContext user, Jwt original) {
        if (!"g5-local-mock".equals(String.valueOf(original.getClaims().get("iss"))) || original.getExpiresAt()==null ||
                !user.hospitalIds().contains(user.activeHospitalId())) throw new IllegalArgumentException("Invalid local context");
        var claims=JwtClaimsSet.builder().issuer("g5-local-mock").subject(user.userId()).issuedAt(Instant.now())
                .expiresAt(original.getExpiresAt()).claim("uid",user.userId()).claim("roles",user.roles())
                .claim("etablissements",user.hospitalIds()).claim("etablissement_actif",user.activeHospitalId());
        if (user.professionalId()!=null && !user.professionalId().isBlank()) claims.claim("inpe",user.professionalId());
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims.build())).getTokenValue();
    }
}
