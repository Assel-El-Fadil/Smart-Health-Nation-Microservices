package ma.smarthealth.g5.portal.patient;

import java.util.List;
import ma.smarthealth.g5.portal.client.G4DpiFhirClient;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PatientRecordService {
    private final G4DpiFhirClient g4Client;

    public PatientRecordService(G4DpiFhirClient g4Client) {
        this.g4Client = g4Client;
    }

    public List<PatientSearchResult> search(String ins, UserContext user) {
        return g4Client.findPatientsByIns(ins, user).stream()
                .map(patient -> new PatientSearchResult(
                        user.roles().contains("MEDECIN") ? patient.patientReference() : null, patient.patientIns(),
                        patient.givenName(), patient.familyName()))
                .toList();
    }

    public PatientIdentity getPatient(String ins, UserContext user) {
        requireDoctor(user);
        return g4Client.getPatientByIns(ins, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
    }

    public List<EncounterSummary> getEncounters(String ins, UserContext user) {
        requireDoctor(user);
        return g4Client.getEncountersByIns(ins, user);
    }

    public PatientClinicalSummary getClinicalSummary(String ins, UserContext user) {
        requireDoctor(user);
        return g4Client.getClinicalSummaryByIns(ins, user);
    }

    public EncounterDetail getEncounter(
            String encounterId, String patientIns, String patientReference, UserContext user) {
        requireDoctor(user);
        return g4Client.getEncounter(encounterId, patientIns, patientReference, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Encounter not found"));
    }

    private void requireDoctor(UserContext user) {
        if (!user.roles().contains("MEDECIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only an authorized physician can access clinical record details");
        }
    }
}
