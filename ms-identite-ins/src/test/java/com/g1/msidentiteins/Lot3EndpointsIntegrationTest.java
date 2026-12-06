package com.g1.msidentiteins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msidentiteins.config.IdentityProperties;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.LocalIdentifierRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.security.PlatformRoles;
import com.g1.msidentiteins.support.TestDatabase;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LOT 3 endpoints (DGSN simulator, identity merge/split, Law 09-08 consent) on the platform's
 * security model: callers authenticate ONLY with JWT access tokens in the format issued by this
 * authorization server - RS256, signed with its key, {@code iss} + {@code aud=platform-api},
 * {@code roles} claim, {@code ins} claim for patients. Identity headers are not trusted.
 * <p>
 * Runs with the {@code dev} profile (ephemeral signing key, seeded LOT 3 data) on MySQL with the
 * Flyway schema (V3 for LOT 3). See {@link TestDatabase} for how the database is provided.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msidentiteins.support.TestDatabase#available", disabledReason = TestDatabase.DISABLED_REASON)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class Lot3EndpointsIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private LocalIdentifierRepository localIdentifierRepository;

    @Autowired
    private JWKSource<SecurityContext> jwkSource;

    @Autowired
    private IdentityProperties identityProperties;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @Test
    @Order(1)
    void healthAndCorrelationIdWork() throws Exception {
        HttpResponse<String> res = get("/health", Map.of());
        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.headers().firstValue("X-Correlation-ID")).isPresent();
        JsonNode json = objectMapper.readTree(res.body());
        assertThat(json.path("status").asText()).isEqualTo("UP");
    }

    @Test
    @Order(2)
    void dgsnVerifySupportsValidStolenNotFoundAndRbac() throws Exception {
        String dgsn = "/api/v1/ins/mock-dgsn/verify?cnie=";

        // Unauthenticated -> 401 with the JSON error body
        HttpResponse<String> anonymous = get(dgsn + "AB123456", Map.of());
        assertThat(anonymous.statusCode()).isEqualTo(401);
        assertThat(anonymous.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(
                value -> assertThat(value).startsWith("Bearer"));
        assertThat(objectMapper.readTree(anonymous.body()).path("code").asText()).isEqualTo("UNAUTHENTICATED");

        // Patient role -> 403
        assertThat(get(dgsn + "AB123456", bearer("pat-alami", "PATIENT", "INS-MA-2026-88492014"))
                .statusCode()).isEqualTo(403);

        Map<String, String> recep = bearer("rec-01", "RECEPTIONNISTE", null);

        // VALID
        HttpResponse<String> valid = get(dgsn + "ab123456", recep);
        assertThat(valid.statusCode()).isEqualTo(200);
        JsonNode validJson = objectMapper.readTree(valid.body());
        assertThat(validJson.path("status").asText()).isEqualTo("VALID");
        assertThat(validJson.path("cnie").asText()).isEqualTo("AB123456");
        assertThat(validJson.path("nom").asText()).isEqualTo("ALAMI");

        HttpResponse<String> valid2 = get(dgsn + "CD789012", recep);
        assertThat(valid2.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(valid2.body()).path("status").asText()).isEqualTo("VALID");

        // STOLEN
        HttpResponse<String> stolen = get(dgsn + "ST999999", recep);
        assertThat(stolen.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(stolen.body()).path("status").asText()).isEqualTo("STOLEN");

        // NOT_FOUND
        HttpResponse<String> notFound = get(dgsn + "XX000000", recep);
        assertThat(notFound.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(notFound.body()).path("status").asText()).isEqualTo("NOT_FOUND");

        // Blank CNIE -> 400
        assertThat(get(dgsn, recep).statusCode()).isEqualTo(400);
    }

    @Test
    @Order(3)
    void mergeAndSplitAreAuditedAndIdempotent() throws Exception {
        String sourceIns = "INS-MA-2026-88492099";
        String targetIns = "INS-MA-2026-88492014";

        String mergePayload = """
                {
                  "source_ins": "%s",
                  "target_ins": "%s",
                  "motif": "Doublon détecté à l'admission"
                }
                """.formatted(sourceIns, targetIns);

        // Patient forbidden from merging -> 403
        HttpResponse<String> forbidden = post("/api/v1/ins/merge", mergePayload,
                bearer("pat-alami", "PATIENT", targetIns));
        assertThat(forbidden.statusCode()).isEqualTo(403);

        // Receptionist executes MERGE
        Map<String, String> recep = bearer("rec-rabat-01", "RECEPTIONNISTE", null);
        HttpResponse<String> mergeRes = post("/api/v1/ins/merge", mergePayload, recep);
        assertThat(mergeRes.statusCode()).isEqualTo(200);
        JsonNode mergeJson = objectMapper.readTree(mergeRes.body());
        assertThat(mergeJson.path("action").asText()).isEqualTo("MERGE");
        assertThat(mergeJson.path("source_status").asText()).isEqualTo("FUSIONNEE");
        assertThat(mergeJson.path("redirect_to_ins").asText()).isEqualTo(targetIns);
        assertThat(mergeJson.path("idempotent").asBoolean()).isFalse();
        assertThat(mergeJson.path("transferred_ipps")).hasSize(1);
        assertThat(mergeJson.path("transferred_ipps").get(0).path("ipp").asText()).isEqualTo("IPP-309");

        // Target now owns 3 IPPs (2 original + 1 transferred)
        Patient target = patientRepository.findByIns(targetIns).orElseThrow();
        List<LocalIdentifier> targetIpps = localIdentifierRepository.findByPatient(target);
        assertThat(targetIpps).hasSize(3);

        // Idempotent replay of MERGE
        HttpResponse<String> replayMerge = post("/api/v1/ins/merge", mergePayload, recep);
        assertThat(replayMerge.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(replayMerge.body()).path("idempotent").asBoolean()).isTrue();

        // SPLIT by an AGENT_AMO
        Map<String, String> amo = bearer("amo-agent-01", "AGENT_AMO", null);
        String splitPayload = """
                {
                  "source_ins": "%s",
                  "target_ins": "%s",
                  "motif": "Correction homonymie après vérification dossier",
                  "action": "SPLIT"
                }
                """.formatted(sourceIns, targetIns);
        HttpResponse<String> splitRes = post("/api/v1/ins/merge", splitPayload, amo);
        assertThat(splitRes.statusCode()).isEqualTo(200);
        JsonNode splitJson = objectMapper.readTree(splitRes.body());
        assertThat(splitJson.path("action").asText()).isEqualTo("SPLIT");
        assertThat(splitJson.path("source_status").asText()).isEqualTo("QUALIFIEE");
        assertThat(splitJson.path("idempotent").asBoolean()).isFalse();
        assertThat(splitJson.path("transferred_ipps")).hasSize(1);
        assertThat(splitJson.path("transferred_ipps").get(0).path("ipp").asText()).isEqualTo("IPP-309");

        // IPP counts restored cleanly
        assertThat(localIdentifierRepository.findByPatient(target)).hasSize(2);
        Patient source = patientRepository.findByIns(sourceIns).orElseThrow();
        assertThat(localIdentifierRepository.findByPatient(source)).hasSize(1);

        // Idempotent replay of SPLIT
        HttpResponse<String> replaySplit = post("/api/v1/ins/merge", splitPayload, amo);
        assertThat(replaySplit.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(replaySplit.body()).path("idempotent").asBoolean()).isTrue();

        // History endpoint lists MERGE & SPLIT logs
        HttpResponse<String> historyRes = get("/api/v1/ins/merge/history?ins=" + sourceIns, recep);
        assertThat(historyRes.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(historyRes.body()).size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    @Order(4)
    void consentEndpointsEnforceLoi0908AndRbac() throws Exception {
        String patientIns = "INS-MA-2026-77120345";
        String otherIns = "INS-MA-2026-88492014";

        Map<String, String> patient = bearer("pat-salma", "PATIENT", patientIns);

        // Patient reads own consent -> 200
        HttpResponse<String> ownGet = get("/api/v1/ins/" + patientIns + "/consent", patient);
        assertThat(ownGet.statusCode()).isEqualTo(200);
        JsonNode ownJson = objectMapper.readTree(ownGet.body());
        assertThat(ownJson.path("care_allowed").asBoolean()).isTrue();
        assertThat(ownJson.path("ai_training_allowed").asBoolean()).isFalse();
        assertThat(ownJson.path("source").asText()).isEqualTo("G1_FALLBACK");

        // Patient reads ANOTHER patient's consent -> 403
        assertThat(get("/api/v1/ins/" + otherIns + "/consent", patient).statusCode()).isEqualTo(403);

        // Medecin cannot overwrite consent -> 403
        String updateBody = """
                { "care_allowed": true, "ai_training_allowed": true }
                """;
        assertThat(put("/api/v1/ins/" + patientIns + "/consent", updateBody,
                bearer("INPE-0451298", "MEDECIN", null)).statusCode()).isEqualTo(403);

        // Patient updates own consent -> 200
        HttpResponse<String> ownPut = put("/api/v1/ins/" + patientIns + "/consent", updateBody, patient);
        assertThat(ownPut.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(ownPut.body()).path("ai_training_allowed").asBoolean()).isTrue();

        // Receptionist toggles consent at admission desk -> 200
        String disableAiBody = """
                { "care_allowed": true, "ai_training_allowed": false }
                """;
        HttpResponse<String> recepPut = put("/api/v1/ins/" + patientIns + "/consent", disableAiBody,
                bearer("rec-fes-02", "RECEPTIONNISTE", null));
        assertThat(recepPut.statusCode()).isEqualTo(200);
        JsonNode recepJson = objectMapper.readTree(recepPut.body());
        assertThat(recepJson.path("ai_training_allowed").asBoolean()).isFalse();
        assertThat(recepJson.path("updated_by").asText()).isEqualTo("rec-fes-02");
    }

    @Test
    @Order(5)
    void identityHeadersAreNotTrusted() throws Exception {
        // The former X-Actor-* header authentication is gone: forged headers grant nothing.
        Map<String, String> forged = Map.of("X-Actor-Role", "RECEPTIONNISTE", "X-Actor-Id", "attacker");
        assertThat(get("/api/v1/ins/mock-dgsn/verify?cnie=AB123456", forged).statusCode()).isEqualTo(401);
        assertThat(post("/api/v1/ins/merge", "{}", forged).statusCode()).isEqualTo(401);
    }

    @Test
    @Order(6)
    void tokenWithoutRolesCanReadButNotUseRoleProtectedEndpoints() throws Exception {
        // e.g. a client_credentials service token: authenticated, no platform role
        Map<String, String> service = bearer("platform-dev-client", null, null);

        assertThat(get("/api/v1/ins/INS-MA-2026-88492014", service).statusCode()).isEqualTo(200);
        assertThat(get("/api/v1/ins/mock-dgsn/verify?cnie=AB123456", service).statusCode()).isEqualTo(403);
        assertThat(get("/api/v1/ins/merge/history", service).statusCode()).isEqualTo(403);
    }

    @Test
    @Order(7)
    void patientTokenSeesOnlyItsOwnIdentity() throws Exception {
        String ownIns = "INS-MA-2026-77120345";
        String otherIns = "INS-MA-2026-88492014";
        Map<String, String> patient = bearer("pat-salma", "PATIENT", ownIns);

        assertThat(get("/api/v1/ins/" + ownIns, patient).statusCode()).isEqualTo(200);
        assertThat(get("/api/v1/ins/" + ownIns.toLowerCase(), patient).statusCode()).isEqualTo(200);
        HttpResponse<String> other = get("/api/v1/ins/" + otherIns, patient);
        assertThat(other.statusCode()).isEqualTo(403);
        assertThat(objectMapper.readTree(other.body()).path("code").asText()).isEqualTo("FORBIDDEN");
        assertThat(get("/api/v1/ins/by-cnie/AB123456", patient).statusCode()).isEqualTo(403);
        assertThat(post("/api/v1/ins/match", "{}", patient).statusCode()).isEqualTo(403);
        assertThat(get("/api/v1/ins/ping", patient).statusCode()).isEqualTo(200);
        assertThat(get("/api/v1/ins/" + otherIns, bearer("pat-no-ins", "PATIENT", null)).statusCode()).isEqualTo(403);

        // professionals (and a person who is both patient and doctor) keep the previous access
        assertThat(get("/api/v1/ins/" + otherIns, bearer("INPE-0451298", "MEDECIN", null)).statusCode()).isEqualTo(200);
        assertThat(get("/api/v1/ins/" + otherIns, bearerRoles("dr-patient", List.of("MEDECIN", "PATIENT"), ownIns))
                .statusCode()).isEqualTo(200);
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, String> bearerRoles(String subject, List<String> roles, String ins) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(identityProperties.issuer())
                .audience(List.of(identityProperties.audience()))
                .subject(subject)
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(900))
                .claim(PlatformRoles.ROLES_CLAIM, roles)
                .claim(PlatformRoles.INS_CLAIM, ins)
                .build();
        String token = new NimbusJwtEncoder(jwkSource).encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        return Map.of("Authorization", "Bearer " + token);
    }

    /**
     * Authorization header with an access token in the exact format this server issues
     * (signed with its own key, configured issuer and audience, roles/ins claims).
     */
    private Map<String, String> bearer(String subject, String role, String ins) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(identityProperties.issuer())
                .audience(List.of(identityProperties.audience()))
                .subject(subject)
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(900));
        if (role != null) {
            claims.claim(PlatformRoles.ROLES_CLAIM, List.of(role));
        }
        if (ins != null) {
            claims.claim(PlatformRoles.INS_CLAIM, ins);
        }
        String token = new NimbusJwtEncoder(jwkSource).encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build())).getTokenValue();
        return Map.of("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> get(String path, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "application/json")
                .GET();
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String jsonBody, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody));
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String path, String jsonBody, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody));
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
