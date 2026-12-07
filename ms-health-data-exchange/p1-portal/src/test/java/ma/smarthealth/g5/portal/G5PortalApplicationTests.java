package ma.smarthealth.g5.portal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@ActiveProfiles({"local", "test"})
@AutoConfigureMockMvc
class G5PortalApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void patientSearchRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/patients/search").param("ins", "INS-DEMO-001"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void doctorCanSearchAndReadFictionalPatientWithDistinctReferences() throws Exception {
        String token = login("doctor-demo");
        MvcResult result = mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "INS-DEMO-001")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patientIns").value("INS-DEMO-001"))
                .andExpect(jsonPath("$[0].patientReference").value("patient-fhir-demo-1001"))
                .andReturn();

        mockMvc.perform(get("/api/v1/patients/INS-DEMO-001/encounters")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].encounterId").value("encounter-fhir-demo-501"));
    }

    @Test
    void hospitalMustBelongToAuthenticatedUser() throws Exception {
        String token = login("receptionist-demo");
        mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "INS-DEMO-001")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-CASA"))
                .andExpect(status().isForbidden());
    }

    @Test
    void receptionistCanSearchButCannotReadClinicalRecord() throws Exception {
        String token = login("receptionist-demo");
        mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "INS-DEMO-001")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].birthDate").doesNotExist())
                .andExpect(jsonPath("$[0].patientReference").doesNotExist());

        mockMvc.perform(get("/api/v1/patients/INS-DEMO-001")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownPatientAndInvalidInsHaveExplicitResponses() throws Exception {
        String token = login("doctor-demo");
        mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "!")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "INS-UNKNOWN-999")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Active-Hospital-Id", "HOSPITAL-RABAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void activeHospitalIsRequired() throws Exception {
        String token = login("doctor-demo");
        mockMvc.perform(get("/api/v1/patients/search")
                        .param("ins", "INS-DEMO-001")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    private String login(String demoUserId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/mock-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"demoUserId\":\"" + demoUserId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
