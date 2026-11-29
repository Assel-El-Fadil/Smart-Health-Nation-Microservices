package com.g1.msfacturationamo.config;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import com.g1.msfacturationamo.web.HealthController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Security + health bootstrap only: no DB, no Docker, no real JWT. */
@WebMvcTest(controllers = HealthController.class)
@Import({SecurityConfig.class, SecurityConfigTest.DummyControllers.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void anonymousHealthIsPublicAndCorrelated() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME));
    }

    @Test
    void anonymousPharmacyPostIsUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(header().string("WWW-Authenticate", Matchers.startsWith("Bearer")));
    }

    @Test
    @WithMockUser(roles = "PATIENT")
    void patientCannotPostPharmacy() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void pharmacistCanPostPharmacy() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "AGENT_AMO")
    void amoAgentCanPostPharmacy() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void consultationStaysAuthenticatedWithoutRoleRestriction() throws Exception {
        mockMvc.perform(get("/api/v1/fse/consultation"))
                .andExpect(status().isOk());
    }

    /** Dummy endpoints make the role assertions unambiguous (no business logic in this test). */
    @TestConfiguration(proxyBeanMethods = false)
    static class DummyControllers {

        @Bean
        PharmacyDummyController pharmacyDummyController() {
            return new PharmacyDummyController();
        }

        @Bean
        ConsultationDummyController consultationDummyController() {
            return new ConsultationDummyController();
        }
    }

    @RestController
    static class PharmacyDummyController {
        @PostMapping("/api/v1/fse/pharmacy")
        ResponseEntity<Void> accept() {
            return ResponseEntity.ok().build();
        }
    }

    @RestController
    static class ConsultationDummyController {
        @GetMapping("/api/v1/fse/consultation")
        ResponseEntity<Void> accept() {
            return ResponseEntity.ok().build();
        }
    }
}
