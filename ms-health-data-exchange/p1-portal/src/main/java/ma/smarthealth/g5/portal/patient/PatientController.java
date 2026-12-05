package ma.smarthealth.g5.portal.patient;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import ma.smarthealth.g5.portal.security.UserContext;
import ma.smarthealth.g5.portal.security.UserContextResolver;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1")
public class PatientController {
    private final PatientRecordService patientRecordService;
    private final UserContextResolver contextResolver;

    public PatientController(PatientRecordService patientRecordService, UserContextResolver contextResolver) {
        this.patientRecordService = patientRecordService;
        this.contextResolver = contextResolver;
    }

    @GetMapping("/patients/search")
    public List<PatientSearchResult> search(
            @RequestParam @NotBlank
            @Pattern(regexp = "[A-Za-z0-9-]{3,64}", message = "INS must contain 3 to 64 letters, digits or hyphens")
            String ins,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        UserContext user = contextResolver.resolve(jwt, activeHospitalId, true);
        return patientRecordService.search(ins, user);
    }

    @GetMapping("/patients/{ins}")
    public PatientIdentity getPatient(
            @PathVariable @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{3,64}") String ins,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        return patientRecordService.getPatient(ins,
                contextResolver.resolve(jwt, activeHospitalId, true));
    }

    @GetMapping("/patients/{ins}/encounters")
    public List<EncounterSummary> getEncounters(
            @PathVariable @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{3,64}") String ins,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        return patientRecordService.getEncounters(ins,
                contextResolver.resolve(jwt, activeHospitalId, true));
    }

    @GetMapping("/patients/{ins}/clinical-summary")
    public PatientClinicalSummary getClinicalSummary(
            @PathVariable @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{3,64}") String ins,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        return patientRecordService.getClinicalSummary(ins,
                contextResolver.resolve(jwt, activeHospitalId, true));
    }

    @GetMapping("/encounters/{encounterId}")
    public EncounterDetail getEncounter(
            @PathVariable String encounterId,
            @RequestParam @NotBlank
            @Pattern(regexp = "[A-Za-z0-9-]{3,64}") String patientIns,
            @RequestParam String patientReference,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String activeHospitalId) {
        return patientRecordService.getEncounter(encounterId, patientIns, patientReference,
                contextResolver.resolve(jwt, activeHospitalId, true));
    }
}
