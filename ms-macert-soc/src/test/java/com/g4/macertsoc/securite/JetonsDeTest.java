package com.g4.macertsoc.securite;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Jetons G1 simulés : le décodeur remplace la vérification JWKS, mais tout le reste de la chaîne
 * (conversion des claims, rôles, référents, règles par route) est le vrai code.
 * Usage : {@code header("Authorization", "Bearer analyste")}.
 */
@TestConfiguration
public class JetonsDeTest {

    static final Map<String, Map<String, Object>> JETONS = Map.of(
            "analyste", Map.of("sub", "salma.benali@macert-sante.ma", "uid", "2210", "roles", List.of("ANALYSTE_CERT")),
            "rssi", Map.of("sub", "y.idrissi@chu-tetouan.ma", "uid", "1187", "roles", List.of("DECLARANT_HOPITAL"),
                    "etablissements", List.of("CHU_TETOUAN", "CHU_FES"), "etablissement_actif", "CHU_TETOUAN"),
            "referent", Map.of("sub", "k.alaoui@identite.sante.ma", "uid", "2047", "roles", List.of("AGENT_AGENCE")),
            "admin", Map.of("sub", "n.elmansouri@macert-sante.ma", "uid", "1001", "roles", List.of("SUPER_ADMIN")),
            "patient", Map.of("sub", "patient@exemple.ma", "uid", "9001", "roles", List.of("PATIENT")),
            "s2", Map.of("sub", "ms-certification-dm-ia"),
            "source", Map.of("sub", "ms-ia-fraude"),
            "hub", Map.of("sub", "ms-entrepot-omop", "scope", "stats.read"));

    @Bean
    JwtDecoder jwtDecoderDeTest() {
        return jeton -> {
            Map<String, Object> claims = JETONS.get(jeton);
            if (claims == null) {
                throw new BadJwtException("Jeton inconnu");
            }
            return Jwt.withTokenValue(jeton).header("alg", "RS256").claims(c -> c.putAll(claims))
                    .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();
        };
    }

    /** Karim (uid 2047) est référent de ms-identite-ins. */
    @Bean
    @Primary
    AnnuaireReferents annuaireDeTest() {
        return uid -> "2047".equals(uid) ? List.of(new ServiceReferent("G1", "ms-identite-ins")) : List.of();
    }
}
