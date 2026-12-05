package ma.smarthealth.g5.discharge.controller;

import ma.smarthealth.g5.discharge.client.g4.G4ResourceNotFoundException;
import ma.smarthealth.g5.discharge.dto.response.*;
import ma.smarthealth.g5.discharge.dto.request.CreateDischargeRequest;
import ma.smarthealth.g5.discharge.domain.DischargeStatus;
import ma.smarthealth.g5.discharge.exception.*;
import ma.smarthealth.g5.discharge.service.MedicalDischargeService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MedicalDischargeControllerTest {
    final MedicalDischargeService service = mock(MedicalDischargeService.class);
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MedicalDischargeController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    final String path = "/api/v1/discharge";

    @Test void validRequestReturns201() throws Exception {
        var workflow = new DischargeResponse(1L, "INS", "ENC-001", "DOC", "HOSP", DischargeStatus.PREPARING, null, null, null);
        when(service.createDischarge(any())).thenReturn(new DischargeDetailsResponse(workflow, List.of()));
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"encounterId\":\"ENC-001\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.workflow.status").value("PREPARING"));
        verify(service).createDischarge(new CreateDischargeRequest("ENC-001"));
    }
    @Test void invalidBodiesReturn400() throws Exception {
        for (String body : new String[]{"", "{}", "{\"encounterId\":null}", "{\"encounterId\":\"\"}", "{\"encounterId\":\"" + "x".repeat(101) + "\"}"}) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        verifyNoInteractions(service);
    }
    @Test void errorsUseProblemDetails() throws Exception {
        when(service.createDischarge(any())).thenThrow(new DischargeAlreadyExistsException(),
                new G4ResourceNotFoundException(G4ResourceNotFoundException.Resource.ENCOUNTER),
                new DischargeValidationException(), new DpiServiceUnavailableException());
        int[] statuses = {409, 404, 422, 503};
        String[] codes = {"DISCHARGE_ALREADY_EXISTS", "G4_ENCOUNTER_NOT_FOUND", "DISCHARGE_VALIDATION_FAILED", "DPI_SERVICE_UNAVAILABLE"};
        for (int i = 0; i < statuses.length; i++) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"encounterId\":\"ENC-001\"}"))
                    .andExpect(status().is(statuses[i])).andExpect(jsonPath("$.code").value(codes[i]));
        }
    }
}
