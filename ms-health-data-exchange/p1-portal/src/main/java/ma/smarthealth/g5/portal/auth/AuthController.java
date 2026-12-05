package ma.smarthealth.g5.portal.auth;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.smarthealth.g5.portal.security.UserContext;
import ma.smarthealth.g5.portal.security.UserContextResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final long TOKEN_TTL_SECONDS = 1800;
    private final String authMode;
    private final JwtEncoder jwtEncoder;
    private final UserContextResolver contextResolver;

    public AuthController(
            JwtEncoder jwtEncoder,
            UserContextResolver contextResolver,
            @Value("${app.auth.mode}") String authMode) {
        this.jwtEncoder = jwtEncoder;
        this.contextResolver = contextResolver;
        this.authMode = authMode;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("mode", authMode.toUpperCase(), "mockLoginEnabled", "mock".equalsIgnoreCase(authMode));
    }

    @PostMapping("/mock-login")
    public TokenResponse mockLogin(@Valid @RequestBody MockLoginRequest request) {
        if (!"mock".equalsIgnoreCase(authMode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Local mock login is disabled");
        }
        DemoAccount account = DemoAccount.forId(request.demoUserId());
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("g5-local-mock")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(TOKEN_TTL_SECONDS))
                .subject(account.userId())
                .claim("name", account.displayName())
                .claim("role", account.role())
                .claim("hospitals", account.hospitalIds())
                .claim("inpe", account.professionalId())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", TOKEN_TTL_SECONDS);
    }

    @GetMapping("/me")
    public UserProfile me(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        UserContext context = contextResolver.resolve(jwt, activeHospitalId, false);
        return new UserProfile(context.userId(), context.displayName(), context.role(),
                context.hospitalIds(), context.activeHospitalId());
    }

    private record DemoAccount(
            String userId, String professionalId, String displayName, String role, List<String> hospitalIds) {
        private static DemoAccount forId(String id) {
            return switch (id) {
                case "doctor-demo" -> new DemoAccount("doctor-100", "INPE-DEMO-001", "Dr Amine Démo", "MEDECIN",
                        List.of("HOSPITAL-RABAT", "HOSPITAL-CASA"));
                case "receptionist-demo" -> new DemoAccount("reception-100", "INPE-DEMO-REC-001",
                        "Salma Réception", "RECEPTIONNISTE",
                        List.of("HOSPITAL-RABAT"));
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown local demo account");
            };
        }
    }

    public record UserProfile(String userId, String displayName, String role,
                              List<String> hospitalIds, String activeHospitalId) {
    }
}
