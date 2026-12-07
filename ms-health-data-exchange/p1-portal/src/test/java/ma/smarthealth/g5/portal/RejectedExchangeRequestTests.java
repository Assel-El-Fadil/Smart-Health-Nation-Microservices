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
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "app.exchange.authorization.mock-decision=REJECTED")
@ActiveProfiles({"local", "test"})
@AutoConfigureMockMvc
class RejectedExchangeRequestTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void clearExchangeRows() {
        jdbc.update("DELETE FROM exchange_request_events");
        jdbc.update("DELETE FROM exchange_requests");
    }

    @Test
    void rejectedRequestCannotRevealDocuments() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/auth/mock-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"demoUserId\":\"doctor-demo\"}"))
                .andExpect(status().isOk()).andReturn();
        String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        MvcResult created = mockMvc.perform(post("/api/v1/exchange/requests")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientIns":"INS-DEMO-001","patientReference":"patient-fhir-demo-1001",
                                 "sourceHospitalId":"HOSPITAL-CASA","documentCategory":"COMPTE_RENDU",
                                 "reason":"Continuité des soins entre établissements"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andReturn();
        String requestId = String.valueOf(JsonPath.<Object>read(created.getResponse().getContentAsString(), "$.requestId"));

        mockMvc.perform(get("/api/v1/exchange/requests/" + requestId + "/documents")
                        .param("documentCategory", "COMPTE_RENDU")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isForbidden());
    }
}
