package com.g4.msmdpclinique;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A really signed token goes through decoding, role conversion and the matrix. */
@SpringBootTest(properties = {
        "mdp.minio.access-key=test",
        "mdp.minio.secret-key=test",
        "mdp.dev.token-mint.enabled=true",
        "eureka.client.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@Testcontainers
class DevTokenMintIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    private static final String ENCOUNTER = """
            {"resourceType":"Encounter","status":"arrived","class":{"code":"AMB"},
             "subject":{"reference":"Patient/pat-001"},
             "period":{"start":"2026-12-04T10:00:00+01:00"},
             "serviceProvider":{"reference":"Organization/CHU-TET-01"}}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void mintedTokensAreAcceptedAndStillSubjectToTheMatrix() throws Exception {
        create(mint("RECEPTIONNISTE"), status().isCreated());
        create(mint("MEDECIN"), status().isForbidden());
        create(mint("RECEPTIONNISTE") + "x", status().isUnauthorized());
    }

    /** Unlike {@code jwt()} in MockMvc tests, this exercises the {@code scope} claim to authority conversion. */
    @Test
    void theStatsScopeClaimOpensStats() throws Exception {
        stats(mintFrom("{\"scopes\":[\"stats.read\"]}"), status().isOk());
        stats(mintFrom("{\"scopes\":[\"comptes.gestion\"]}"), status().isForbidden());
        stats(mint("MEDECIN"), status().isForbidden());
    }

    private String mint(String role) throws Exception {
        return mintFrom("{\"uid\":\"42\",\"roles\":[\"" + role + "\"]}");
    }

    private String mintFrom(String request) throws Exception {
        String response = mvc.perform(post("/dev/mint-token").contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("access_token").asText();
    }

    private void stats(String token, org.springframework.test.web.servlet.ResultMatcher expected) throws Exception {
        mvc.perform(get("/fhir/v1/mdp/stats").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(expected);
    }

    private void create(String token, org.springframework.test.web.servlet.ResultMatcher expected) throws Exception {
        mvc.perform(post("/fhir/v1/mdp/Encounter").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(ENCOUNTER))
                .andExpect(expected);
    }
}
