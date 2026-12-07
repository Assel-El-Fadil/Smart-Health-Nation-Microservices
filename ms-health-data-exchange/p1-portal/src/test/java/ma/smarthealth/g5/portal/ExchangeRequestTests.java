package ma.smarthealth.g5.portal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.context.ActiveProfiles;
import ma.smarthealth.g5.portal.exchange.ExchangeRequestService;

@SpringBootTest
@ActiveProfiles({"local", "test"})
@AutoConfigureMockMvc
class ExchangeRequestTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ExchangeRequestService exchangeRequestService;

    @BeforeEach
    void clearExchangeRows() {
        jdbc.update("DELETE FROM exchange_request_events");
        jdbc.update("DELETE FROM exchange_requests");
    }

    @Test
    void doctorCanCreateAndTrackARequestAndItsEvents() throws Exception {
        String token = login("doctor-demo");
        mockMvc.perform(get("/api/v1/exchange/options")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceHospitalIds[0]").value("HOSPITAL-CASA"))
                .andExpect(jsonPath("$.documentCategories[0]").value("COMPTE_RENDU"));
        MvcResult created = createRequest(token, "COMPTE_RENDU", "INS-DEMO-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_AUTHORIZATION"))
                .andExpect(jsonPath("$.requestingUserId").value("doctor-100"))
                .andExpect(jsonPath("$.requestingDoctorId").value("INPE-DEMO-001"))
                .andExpect(jsonPath("$.targetHospitalId").value("HOSPITAL-RABAT"))
                .andReturn();
        String requestId = String.valueOf(JsonPath.<Object>read(created.getResponse().getContentAsString(), "$.requestId"));

        mockMvc.perform(get("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .param("patientIns", "INS-DEMO-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestId").value(requestId));

        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId + "/events")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("REQUEST_CREATED"))
                .andExpect(jsonPath("$[1].eventType").value("AUTHORIZATION_AWAITING_AUTHORIZATION"))
                .andExpect(jsonPath("$[1].details").exists());

        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId + "/documents")
                        .param("documentCategory", "COMPTE_RENDU")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsMissingFieldsMismatchedPatientAndDuplicateActiveRequests() throws Exception {
        String token = login("doctor-demo");
        mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        String mismatch = requestBody("INS-DEMO-001", "patient-other", "RESULTAT_BIOLOGIE");
        mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mismatch))
                .andExpect(status().isForbidden());

        createRequest(token, "IMAGERIE", "INS-DEMO-002").andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("INS-DEMO-002",
                                "patient-fhir-demo-1002", "IMAGERIE")))
                .andExpect(status().isConflict());
    }

    @Test
    void requestCreationIsRestrictedToDoctorsAndConfiguredExternalHospitals() throws Exception {
        String receptionist = login("receptionist-demo");
        mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + receptionist)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("INS-DEMO-001",
                                "patient-fhir-demo-1001", "COMPTE_RENDU")))
                .andExpect(status().isForbidden());

        String doctor = login("doctor-demo");
        mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + doctor)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientIns":"INS-DEMO-001","patientReference":"patient-fhir-demo-1001",
                                 "sourceHospitalId":"HOSPITAL-UNKNOWN","documentCategory":"COMPTE_RENDU",
                                 "reason":"Continuité des soins après transfert"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requestDetailsArePrivateToTheRequestingDoctorAndHospital() throws Exception {
        String owner = login("doctor-demo");
        MvcResult created = createRequest(owner, "COMPTE_RENDU", "INS-DEMO-001")
                .andExpect(status().isOk())
                .andReturn();
        String requestId = String.valueOf(JsonPath.<Object>read(created.getResponse().getContentAsString(), "$.requestId"));
        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId)
                        .header("Authorization", "Bearer " + owner)
                        .header("X-Active-Hospital-Id", "HOSPITAL-CASA"))
                .andExpect(status().isNotFound());
    }

    @Test
    void expiresPendingRequestsAndRecordsTheTransition() throws Exception {
        String token = login("doctor-demo");
        MvcResult created = createRequest(token, "COMPTE_RENDU", "INS-DEMO-001")
                .andExpect(status().isOk())
                .andReturn();
        String requestId = String.valueOf(JsonPath.<Object>read(created.getResponse().getContentAsString(), "$.requestId"));
        jdbc.update("UPDATE exchange_requests SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.valueOf("2000-01-01 00:00:00"), Long.valueOf(requestId));

        exchangeRequestService.expirePendingRequests();

        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId)
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));
        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId + "/events")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[2].eventType").value("REQUEST_EXPIRED"));
    }

    private ResultActions createRequest(String token, String category, String ins) throws Exception {
        return mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(ins,
                                ins.equals("INS-DEMO-001") ? "patient-fhir-demo-1001" : "patient-fhir-demo-1002",
                                category)));
    }

    private String requestBody(String ins, String patientReference, String category) {
        String encounterId = ins.equals("INS-DEMO-001")
                ? "\"encounter-fhir-demo-501\"" : "null";
        return """
                {"patientIns":"%s","patientReference":"%s","encounterId":%s,
                 "sourceHospitalId":"HOSPITAL-CASA","documentCategory":"%s",
                 "reason":"Continuité des soins entre établissements"}
                """.formatted(ins, patientReference, encounterId, category);
    }

    private String login(String demoUserId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/mock-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"demoUserId\":\"" + demoUserId + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
