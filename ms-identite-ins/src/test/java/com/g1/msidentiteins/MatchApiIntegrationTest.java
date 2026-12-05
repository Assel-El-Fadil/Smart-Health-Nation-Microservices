package com.g1.msidentiteins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msidentiteins.config.IdentityProperties;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.security.PlatformRoles;
import com.g1.msidentiteins.support.TestDatabase;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LOT 2 match API over real HTTP on the real MySQL/Flyway schema (V1-V4). All callers use a JWT
 * signed by this server itself (RS256, configured issuer/audience, {@code roles} claim).
 *
 * <p>The dev seeder is switched off and every row owned by this class uses the {@code LOT2IT-}
 * INS / {@code L2IT} CNIE prefixes: setup and teardown delete only those rows, never the seeded
 * LOT 3 identities. The whole class is reported as SKIPPED when neither Docker nor an external
 * {@code IT_DB_*} database is available (see {@link TestDatabase}).</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "app.seed.enabled=false"})
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msidentiteins.support.TestDatabase#available", disabledReason = TestDatabase.DISABLED_REASON)
class MatchApiIntegrationTest {

    private static final String INS_PREFIX = "LOT2IT-";
    private static final String CNIE_PREFIX = "L2IT";
    private static final String CORRELATION_HEADER = "X-Correlation-ID";
    private static final String RECEPTIONNISTE = "RECEPTIONNISTE";

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JWKSource<SecurityContext> jwkSource;

    @Autowired
    private IdentityProperties identityProperties;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @BeforeEach
    void cleanBefore() {
        deleteOwnRows();
    }

    @AfterEach
    void cleanAfter() {
        deleteOwnRows();
    }

    @Test
    void flywayV4AndCorrelationAreActive() throws Exception {
        List<String> versions = jdbcTemplate.queryForList(
                "select version from flyway_schema_history where success = 1", String.class);
        assertThat(versions).contains("4");
        assertThat(indexColumns("patient", "ix_patient_sexe_dob")).containsExactly("sexe", "date_naissance");
        assertThat(indexColumns("local_identifier", "ix_local_identifier_patient")).containsExactly("patient_id");

        String ins = ins("CORR");
        jdbcInsertPatient(ins, "L2IT0001", "CORRELATION", "TEST", LocalDate.of(1988, 4, 12), "M",
                IdentityStatus.QUALIFIEE, null, true, false);

        HttpResponse<String> response = get("/api/v1/ins/" + ins, auth(), "lot2it-corr-123");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue(CORRELATION_HEADER)).hasValue("lot2it-corr-123");
        JsonNode json = objectMapper.readTree(response.body());
        assertThat(json.path("ins").asText()).isEqualTo(ins);
        assertThat(json.path("match_status").asText()).isEqualTo("RESOLUTION_INS");
        assertThat(json.path("match_score").isNull()).isTrue();
    }

    @Test
    void deterministicInsAndCnie() throws Exception {
        String ins = ins("DET");
        String cnie = "L2IT0002";
        long patientId = jdbcInsertPatient(ins, cnie, "DETALAMI", "Youssef", LocalDate.of(1988, 4, 12), "M",
                IdentityStatus.QUALIFIEE, null, true, false);
        jdbcInsertIpp(patientId, "LOT2IT_HOSP", "LOT2IT-IP-1");
        jdbcInsertIpp(patientId, "LOT2IT_CASA", "LOT2IT-IP-2");

        HttpResponse<String> byIns = post("/api/v1/ins/match", json(Map.of("ins", "lot2it-det")), auth());
        assertThat(byIns.statusCode()).isEqualTo(200);
        JsonNode byInsJson = objectMapper.readTree(byIns.body());
        assertThat(byInsJson.path("match_status").asText()).isEqualTo("MATCH_DETERMINISTE_INS");
        assertThat(byInsJson.path("match_score").asDouble()).isEqualTo(1.0d);
        assertThat(byInsJson.path("ins").asText()).isEqualTo(ins);
        JsonNode ipps = byInsJson.path("ipps");
        assertThat(ipps.size()).isEqualTo(2);
        assertThat(ipps.findValuesAsText("establishment_code"))
                .containsExactlyInAnyOrder("LOT2IT_HOSP", "LOT2IT_CASA");
        assertThat(ipps.findValuesAsText("ipp")).containsExactlyInAnyOrder("LOT2IT-IP-1", "LOT2IT-IP-2");

        HttpResponse<String> byCnie = post("/api/v1/ins/match", json(Map.of("cnie", "l2it0002")), auth());
        assertThat(byCnie.statusCode()).isEqualTo(200);
        JsonNode byCnieJson = objectMapper.readTree(byCnie.body());
        assertThat(byCnieJson.path("match_status").asText()).isEqualTo("MATCH_DETERMINISTE_CNIE");
        assertThat(byCnieJson.path("match_score").asDouble()).isEqualTo(1.0d);
        assertThat(byCnieJson.path("ins").asText()).isEqualTo(ins);
    }

    @Test
    void duplicateCnieIsAmbiguousUnlessIppDisambiguates() throws Exception {
        String cnie = "L2IT0003";
        String withIppIns = ins("CNIE-A");
        String otherIns = ins("CNIE-B");
        long withIppId = jdbcInsertPatient(withIppIns, cnie, "AMBIGU", "QUAL", LocalDate.of(1988, 4, 12), "M",
                IdentityStatus.QUALIFIEE, null, true, false);
        jdbcInsertIpp(withIppId, "LOT2IT_HOSP", "LOT2IT-IP-A");
        // Same status as the first duplicate: no status priority can break the tie.
        jdbcInsertPatient(otherIns, cnie, "AMBIGU", "AUTR", LocalDate.of(1988, 4, 13), "F",
                IdentityStatus.QUALIFIEE, null, true, false);

        HttpResponse<String> ambiguous = post("/api/v1/ins/match",
                json(Map.of("cnie", "l2it0003")), auth());
        assertThat(ambiguous.statusCode()).isEqualTo(422);
        JsonNode ambiguousJson = objectMapper.readTree(ambiguous.body());
        assertThat(ambiguousJson.path("code").asText()).isEqualTo("MATCH_AMBIGU");
        assertThat(ambiguousJson.path("match_candidats").findValuesAsText("ins"))
                .containsExactlyInAnyOrder(withIppIns, otherIns);

        int ippsBefore = ippCount(withIppId);
        Map<String, Object> disambiguated = new LinkedHashMap<>();
        disambiguated.put("cnie", "l2it0003");
        disambiguated.put("local_identifier",
                Map.of("establishment_code", "LOT2IT_HOSP", "ipp", "LOT2IT-IP-A"));
        HttpResponse<String> exact = post("/api/v1/ins/match", json(disambiguated), auth());
        assertThat(exact.statusCode()).isEqualTo(200);
        JsonNode exactJson = objectMapper.readTree(exact.body());
        assertThat(exactJson.path("ins").asText()).isEqualTo(withIppIns);
        assertThat(exactJson.path("match_status").asText()).isEqualTo("MATCH_DETERMINISTE_CNIE");
        assertThat(ippCount(withIppId)).isEqualTo(ippsBefore);

        HttpResponse<String> byCnie = get("/api/v1/ins/by-cnie/" + cnie, auth());
        assertThat(byCnie.statusCode()).isEqualTo(409);
        assertThat(objectMapper.readTree(byCnie.body()).path("code").asText()).isEqualTo("CNIE_AMBIGU");
    }

    @Test
    void probabilisticMatchHasExpectedScoreAndNoWrite() throws Exception {
        String ins = ins("PROBA");
        // Born 1979, not 1988: the LOT 3 dev seeder commits two "ALAMI Youssef 1988-04-12" identities
        // into the shared test database, which would fall in the +/- 1 year candidate window and make
        // this match ambiguous. Same names and same one-day gap, so the expected score is unchanged.
        long patientId = jdbcInsertPatient(ins, "L2IT0004", "ALAMI", "Youssef", LocalDate.of(1979, 4, 12), "M",
                IdentityStatus.QUALIFIEE, null, true, false);
        jdbcInsertIpp(patientId, "LOT2IT_PROBA", "LOT2IT-IP-P1");
        int ippsBefore = ippCount(patientId);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("nom", "AL AMI");
        request.put("prenom", "Yussef");
        request.put("date_naissance", "1979-04-13");
        request.put("sexe", "M");

        HttpResponse<String> possible = post("/api/v1/ins/match", json(request), auth());
        assertThat(possible.statusCode()).isEqualTo(200);
        JsonNode possibleJson = objectMapper.readTree(possible.body());
        assertThat(possibleJson.path("match_status").asText()).isEqualTo("MATCH_POSSIBLE");
        assertThat(possibleJson.path("match_score").asDouble()).isBetween(0.80d, 0.90d);
        assertThat(possibleJson.path("ins").asText()).isEqualTo(ins);
        assertThat(ippCount(patientId)).isEqualTo(ippsBefore);

        HttpResponse<String> empty = post("/api/v1/ins/match", "{}", auth());
        assertThat(empty.statusCode()).isEqualTo(400);
        assertThat(objectMapper.readTree(empty.body()).path("code").asText()).isEqualTo("VALIDATION_ERROR");

        Map<String, Object> unknown = new LinkedHashMap<>();
        unknown.put("nom", "ZZZZZZZZ");
        unknown.put("date_naissance", "1970-01-01");
        HttpResponse<String> notFound = post("/api/v1/ins/match", json(unknown), auth());
        assertThat(notFound.statusCode()).isEqualTo(404);
        assertThat(objectMapper.readTree(notFound.body()).path("code").asText()).isEqualTo("INS_INTROUVABLE");
    }

    @Test
    void mergedInsResolutionAndCycle() throws Exception {
        String insA = ins("MERGE-A");
        String insB = ins("MERGE-B");
        String insC = ins("MERGE-C");
        jdbcInsertPatient(insA, "L2IT0005", "MERGED", "SOURCE", LocalDate.of(1980, 1, 1), "M",
                IdentityStatus.FUSIONNEE, insB, true, false);
        jdbcInsertPatient(insB, "L2IT0006", "MERGED", "TARGET", LocalDate.of(1980, 1, 2), "F",
                IdentityStatus.QUALIFIEE, null, true, false);

        HttpResponse<String> resolved = get("/api/v1/ins/" + insA, auth());
        assertThat(resolved.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(resolved.body()).path("ins").asText()).isEqualTo(insB);

        jdbcInsertPatient(insC, "L2IT0007", "MERGED", "CYCLE", LocalDate.of(1980, 1, 3), "M",
                IdentityStatus.FUSIONNEE, insA, true, false);
        jdbcTemplate.update("update patient set merged_into_ins = ? where ins = ?", insC, insA);

        HttpResponse<String> cyclicGet = get("/api/v1/ins/" + insA, auth());
        assertThat(cyclicGet.statusCode()).isEqualTo(409);
        assertThat(objectMapper.readTree(cyclicGet.body()).path("code").asText()).isEqualTo("INS_CYCLE");

        HttpResponse<String> cyclicMatch = post("/api/v1/ins/match", json(Map.of("ins", insA)), auth());
        assertThat(cyclicMatch.statusCode()).isEqualTo(409);
        assertThat(objectMapper.readTree(cyclicMatch.body()).path("code").asText()).isEqualTo("INS_CYCLE");
    }

    @Test
    void authAndJsonErrors() throws Exception {
        HttpResponse<String> unauthenticated = post("/api/v1/ins/match", json(Map.of("ins", ins("AUTH"))),
                Map.of());
        assertThat(unauthenticated.statusCode()).isEqualTo(401);
        assertThat(objectMapper.readTree(unauthenticated.body()).path("code").asText())
                .isEqualTo("UNAUTHENTICATED");

        HttpResponse<String> unknownIns = get("/api/v1/ins/" + ins("UNKNOWN"), auth());
        assertThat(unknownIns.statusCode()).isEqualTo(404);
        assertThat(objectMapper.readTree(unknownIns.body()).path("code").asText())
                .isEqualTo("INS_INTROUVABLE");

        HttpResponse<String> invalidIns = get("/api/v1/ins/bad%20ins%21", auth());
        assertThat(invalidIns.statusCode()).isEqualTo(400);
        assertThat(objectMapper.readTree(invalidIns.body()).path("code").asText()).isEqualTo("INS_INVALIDE");
    }

    // ------------------------------------------------------------------ helpers

    /** Token minted with this server's own key, exactly as its authorization server issues them. */
    private Map<String, String> auth() {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(identityProperties.issuer())
                .audience(List.of(identityProperties.audience()))
                .subject("lot2it-receptionniste")
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(900))
                .claim(PlatformRoles.ROLES_CLAIM, List.of(RECEPTIONNISTE));
        String token = new NimbusJwtEncoder(jwkSource).encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build())).getTokenValue();
        return Map.of("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> get(String path, Map<String, String> headers) throws Exception {
        return get(path, headers, null);
    }

    private HttpResponse<String> get(String path, Map<String, String> headers, String correlationId)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "application/json")
                .GET();
        if (correlationId != null) {
            builder.header(CORRELATION_HEADER, correlationId);
        }
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static String ins(String suffix) {
        return INS_PREFIX + suffix;
    }

    private long jdbcInsertPatient(String ins, String cnie, String nom, String prenom, LocalDate dateNaissance,
                                   String sexe, IdentityStatus statut, String mergedIntoIns,
                                   boolean droitsOuverts, boolean statutAld) {
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "insert into patient (ins, cnie, nom, prenom, date_naissance, sexe, statut, "
                            + "merged_into_ins, organisme_amo, droits_ouverts, statut_ald) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
            ps.setString(1, ins);
            ps.setString(2, cnie);
            ps.setString(3, nom);
            ps.setString(4, prenom);
            ps.setDate(5, Date.valueOf(dateNaissance));
            ps.setString(6, sexe);
            ps.setString(7, statut.name());
            ps.setString(8, mergedIntoIns);
            ps.setString(9, "CNSS");
            ps.setBoolean(10, droitsOuverts);
            ps.setBoolean(11, statutAld);
            return ps;
        });
        return jdbcTemplate.queryForObject("select id from patient where ins = ?", Long.class, ins);
    }

    private void jdbcInsertIpp(long patientId, String establishmentCode, String ipp) {
        jdbcTemplate.update(
                "insert into local_identifier (establishment_code, ipp, patient_id) values (?, ?, ?)",
                establishmentCode, ipp, patientId);
    }

    private int ippCount(long patientId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from local_identifier where patient_id = ?", Integer.class, patientId);
    }

    private void deleteOwnRows() {
        List<Long> patientIds = jdbcTemplate.queryForList(
                "select id from patient where ins like ?", Long.class, INS_PREFIX + "%");
        if (!patientIds.isEmpty()) {
            String placeholders = String.join(",", Collections.nCopies(patientIds.size(), "?"));
            jdbcTemplate.update("delete from local_identifier where patient_id in (" + placeholders + ")",
                    patientIds.toArray());
        }
        jdbcTemplate.update("delete from patient where ins like ?", INS_PREFIX + "%");
    }

    private List<String> indexColumns(String table, String indexName) {
        return jdbcTemplate.queryForList(
                "select COLUMN_NAME from information_schema.STATISTICS "
                        + "where TABLE_SCHEMA = database() and TABLE_NAME = ? and INDEX_NAME = ? "
                        + "order by SEQ_IN_INDEX",
                String.class, table, indexName);
    }
}
