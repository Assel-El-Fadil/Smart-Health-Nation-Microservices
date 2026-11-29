package com.g1.msfacturationamo.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.config.SecurityConfig;
import com.g1.msfacturationamo.service.ExceptionCodes;
import com.g1.msfacturationamo.service.PostFsePharmacyService;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PharmacyFseResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web layer contract: snake_case, validation, header propagation and ApiException mapping. */
@WebMvcTest(controllers = PharmacyFseController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class PharmacyFseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private PostFsePharmacyService service;

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void validRequestReturnsSnakeCaseBodyAndPropagatesIdempotencyKey() throws Exception {
        when(service.submit(any(PharmacyDispensationRequest.class), any()))
                .thenReturn(successResponse(false));

        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "KEY-42")
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fse_id").value("FSE-PH-2026-00417"))
                .andExpect(jsonPath("$.dispensation_id").value("DISP-2026-00417"))
                .andExpect(jsonPath("$.statut_fse").value("RECUE"))
                .andExpect(jsonPath("$.statut_liquidation").value("EN_ATTENTE_LIQUIDATION"))
                .andExpect(jsonPath("$.base_tnr").doesNotExist())
                .andExpect(jsonPath("$.idempotent").value(false))
                .andExpect(jsonPath("$.mode").value("STUB"))
                .andExpect(jsonPath("$.correlation_id").value("corr-42"))
                .andExpect(header().doesNotExist("Location"));

        verify(service).submit(any(PharmacyDispensationRequest.class), eq("KEY-42"));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void emptyBodyIsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ExceptionCodes.VALIDATION_ERROR));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void zeroQuantityIsValidationError() throws Exception {
        PharmacyDispensationRequest invalid = new PharmacyDispensationRequest(
                "DISP-2026-00417", "FSE-PH-2026-00417", "INS-MA-2026-77120345",
                "ORD-2026-00318", LocalDate.of(2026, 11, 28), "CIP-3400930123456", 0,
                new BigDecimal("24.50"), "PHARMACIE_RABAT_014", "CNOPS", "INPE-PH-00881");

        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ExceptionCodes.VALIDATION_ERROR));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void malformedJsonIsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dispensation_id\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ExceptionCodes.VALIDATION_ERROR));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void serviceApiExceptionIsMappedToItsStatusAndCode() throws Exception {
        when(service.submit(any(PharmacyDispensationRequest.class), any())).thenThrow(
                new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        ExceptionCodes.DROITS_FERMES, "Droits AMO fermés."));

        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(ExceptionCodes.DROITS_FERMES));
    }

    private static PharmacyFseResponse successResponse(boolean idempotent) {
        return new PharmacyFseResponse(
                "FSE-PH-2026-00417", "DISP-2026-00417", "INS-MA-2026-77120345",
                "RECUE", "EN_ATTENTE_LIQUIDATION", null, null, null, null,
                idempotent, "STUB", "corr-42");
    }

    private static PharmacyDispensationRequest validRequest() {
        return new PharmacyDispensationRequest(
                "DISP-2026-00417", "FSE-PH-2026-00417", "INS-MA-2026-77120345",
                "ORD-2026-00318", LocalDate.of(2026, 11, 28), "CIP-3400930123456", 2,
                new BigDecimal("24.50"), "PHARMACIE_RABAT_014", "CNOPS", "INPE-PH-00881");
    }
}
