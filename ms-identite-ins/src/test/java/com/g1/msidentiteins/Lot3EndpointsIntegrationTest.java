package com.g1.msidentiteins;

import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.LocalIdentifierRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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

    @Value("${app.security.jwt-secret:change-me-in-production}")
    private String jwtSecret;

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
        // Unauthenticated -> 401
        assertThat(get("/mock-dgsn/verify?cnie=AB123456", Map.of()).statusCode()).isEqualTo(401);

        // Patient role -> 403
        assertThat(get("/mock-dgsn/verify?cnie=AB123456",
                Map.of("X-Actor-Role", "PATIENT", "X-Actor-Ins", "INS-MA-2026-88492014"))
                .statusCode()).isEqualTo(403);

        Map<String, String> recepHeaders = Map.of(
                "X-Actor-Role", "RECEPTIONNISTE",
                "X-Actor-Id", "rec-01");

        // VALID
        HttpResponse<String> valid = get("/mock-dgsn/verify?cnie=ab123456", recepHeaders);
        assertThat(valid.statusCode()).isEqualTo(200);
        JsonNode validJson = objectMapper.readTree(valid.body());
        assertThat(validJson.path("status").asText()).isEqualTo("VALID");
        assertThat(validJson.path("cnie").asText()).isEqualTo("AB123456");
        assertThat(validJson.path("nom").asText()).isEqualTo("ALAMI");

        // Gateway-prefixed alias also works
        HttpResponse<String> validViaPrefix = get("/api/v1/ins/mock-dgsn/verify?cnie=CD789012", recepHeaders);
        assertThat(validViaPrefix.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(validViaPrefix.body()).path("status").asText()).isEqualTo("VALID");

        // STOLEN
        HttpResponse<String> stolen = get("/mock-dgsn/verify?cnie=ST999999", recepHeaders);
        assertThat(stolen.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(stolen.body()).path("status").asText()).isEqualTo("STOLEN");

        // NOT_FOUND
        HttpResponse<String> notFound = get("/mock-dgsn/verify?cnie=XX000000", recepHeaders);
        assertThat(notFound.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(notFound.body()).path("status").asText()).isEqualTo("NOT_FOUND");

        // Blank CNIE -> 400
        assertThat(get("/mock-dgsn/verify?cnie=", recepHeaders).statusCode()).isEqualTo(400);
    }

    @Test
    @Order(3)
    void mergeAndSplitAreAuditedAndIdempotent() throws Exception {
        String sourceIns = "INS-MA-2026-88492099";
        String targetIns = "INS-MA-2026-88492014";

        // Patient forbidden from merging -> 403
        String mergePayload = """
                {
                  "source_ins": "%s",
                  "target_ins": "%s",
                  "motif": "Doublon détecté à l'admission"
                }
                """.formatted(sourceIns, targetIns);

        HttpResponse<String> forbidden = post("/api/v1/ins/merge", mergePayload,
                Map.of("X-Actor-Role", "PATIENT", "X-Actor-Ins", targetIns));
        assertThat(forbidden.statusCode()).isEqualTo(403);

        // Receptionist executes MERGE
        Map<String, String> recepHeaders = Map.of(
                "X-Actor-Role", "RECEPTIONNISTE",
                "X-Actor-Id", "rec-rabat-01");
        HttpResponse<String> mergeRes = post("/api/v1/ins/merge", mergePayload, recepHeaders);
        assertThat(mergeRes.statusCode()).isEqualTo(200);
        JsonNode mergeJson = objectMapper.readTree(mergeRes.body());
        assertThat(mergeJson.path("action").asText()).isEqualTo("MERGE");
        assertThat(mergeJson.path("source_status").asText()).isEqualTo("FUSIONNEE");
        assertThat(mergeJson.path("redirect_to_ins").asText()).isEqualTo(targetIns);
        assertThat(mergeJson.path("idempotent").asBoolean()).isFalse();
        assertThat(mergeJson.path("transferred_ipps")).hasSize(1);
        assertThat(mergeJson.path("transferred_ipps").get(0).path("ipp").asText()).isEqualTo("IPP-309");

        // Verify target now owns 3 IPPs (2 original + 1 transferred)
        Patient target = patientRepository.findByIns(targetIns).orElseThrow();
        List<LocalIdentifier> targetIpps = localIdentifierRepository.findByPatient(target);
        assertThat(targetIpps).hasSize(3);

        // Idempotent replay of MERGE
        HttpResponse<String> replayMerge = post("/api/v1/ins/merge", mergePayload, recepHeaders);
        assertThat(replayMerge.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(replayMerge.body()).path("idempotent").asBoolean()).isTrue();

        // Execute SPLIT via AGENT_AMO with Bearer HS256 JWT (simulating LOT 1 central IAM)
        String jwt = createHs256Jwt("amo-agent-01", "AGENT_AMO", null);
        String splitPayload = """
                {
                  "source_ins": "%s",
                  "target_ins": "%s",
                  "motif": "Correction homonymie après vérification dossier",
                  "action": "SPLIT"
                }
                """.formatted(sourceIns, targetIns);
        HttpResponse<String> splitRes = post("/api/v1/ins/merge", splitPayload,
                Map.of("Authorization", "Bearer " + jwt));
        assertThat(splitRes.statusCode()).isEqualTo(200);
        JsonNode splitJson = objectMapper.readTree(splitRes.body());
        assertThat(splitJson.path("action").asText()).isEqualTo("SPLIT");
        assertThat(splitJson.path("source_status").asText()).isEqualTo("QUALIFIEE");
        assertThat(splitJson.path("idempotent").asBoolean()).isFalse();
        assertThat(splitJson.path("transferred_ipps")).hasSize(1);
        assertThat(splitJson.path("transferred_ipps").get(0).path("ipp").asText()).isEqualTo("IPP-309");

        // Verify IPP counts restored cleanly
        assertThat(localIdentifierRepository.findByPatient(target)).hasSize(2);
        Patient source = patientRepository.findByIns(sourceIns).orElseThrow();
        assertThat(localIdentifierRepository.findByPatient(source)).hasSize(1);

        // Idempotent replay of SPLIT
        HttpResponse<String> replaySplit = post("/api/v1/ins/merge", splitPayload,
                Map.of("Authorization", "Bearer " + jwt));
        assertThat(replaySplit.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(replaySplit.body()).path("idempotent").asBoolean()).isTrue();

        // History endpoint lists MERGE & SPLIT logs
        HttpResponse<String> historyRes = get("/api/v1/ins/merge/history?ins=" + sourceIns, recepHeaders);
        assertThat(historyRes.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(historyRes.body()).size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    @Order(4)
    void consentEndpointsEnforceLoi0908AndRbac() throws Exception {
        String patientIns = "INS-MA-2026-77120345";
        String otherIns = "INS-MA-2026-88492014";

        String patientJwt = createHs256Jwt("pat-salma", "PATIENT", patientIns);
        Map<String, String> patientAuth = Map.of("Authorization", "Bearer " + patientJwt);

        // Patient reads own consent -> 200
        HttpResponse<String> ownGet = get("/api/v1/ins/" + patientIns + "/consent", patientAuth);
        assertThat(ownGet.statusCode()).isEqualTo(200);
        JsonNode ownJson = objectMapper.readTree(ownGet.body());
        assertThat(ownJson.path("care_allowed").asBoolean()).isTrue();
        assertThat(ownJson.path("ai_training_allowed").asBoolean()).isFalse();
        assertThat(ownJson.path("source").asText()).isEqualTo("G1_FALLBACK");

        // Patient reads ANOTHER patient's consent -> 403
        assertThat(get("/api/v1/ins/" + otherIns + "/consent", patientAuth).statusCode()).isEqualTo(403);

        // Medecin cannot overwrite consent -> 403
        String updateBody = """
                { "care_allowed": true, "ai_training_allowed": true }
                """;
        assertThat(put("/api/v1/ins/" + patientIns + "/consent", updateBody,
                Map.of("X-Actor-Role", "MEDECIN", "X-Actor-Id", "INPE-0451298")).statusCode())
                .isEqualTo(403);

        // Patient updates own consent -> 200
        HttpResponse<String> ownPut = put("/api/v1/ins/" + patientIns + "/consent", updateBody, patientAuth);
        assertThat(ownPut.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(ownPut.body()).path("ai_training_allowed").asBoolean()).isTrue();

        // Receptionist toggles consent at admission desk -> 200
        String disableAiBody = """
                { "care_allowed": true, "ai_training_allowed": false }
                """;
        HttpResponse<String> recepPut = put("/api/v1/ins/" + patientIns + "/consent", disableAiBody,
                Map.of("X-Actor-Role", "RECEPTIONNISTE", "X-Actor-Id", "rec-fes-02"));
        assertThat(recepPut.statusCode()).isEqualTo(200);
        JsonNode recepJson = objectMapper.readTree(recepPut.body());
        assertThat(recepJson.path("ai_training_allowed").asBoolean()).isFalse();
        assertThat(recepJson.path("updated_by").asText()).isEqualTo("rec-fes-02");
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

    private String createHs256Jwt(String sub, String role, String ins) throws Exception {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String header = enc.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        long exp = Instant.now().plusSeconds(3600).getEpochSecond();
        String payloadJson = ins == null
                ? "{\"sub\":\"%s\",\"role\":\"%s\",\"exp\":%d}".formatted(sub, role, exp)
                : "{\"sub\":\"%s\",\"role\":\"%s\",\"ins\":\"%s\",\"exp\":%d}".formatted(sub, role, ins, exp);
        String payload = enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = enc.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + signature;
    }
}
