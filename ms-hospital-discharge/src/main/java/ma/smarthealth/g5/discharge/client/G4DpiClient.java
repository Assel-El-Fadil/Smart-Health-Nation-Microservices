package ma.smarthealth.g5.discharge.client;

import ma.smarthealth.g5.discharge.dto.CreateEncounterRequest;
import ma.smarthealth.g5.discharge.dto.EncounterSummaryDto;
import ma.smarthealth.g5.discharge.dto.PatientSummaryDto;

import java.util.List;
import java.util.Optional;

public interface G4DpiClient {

    Optional<PatientSummaryDto> findPatientByIns(String ins);

    List<EncounterSummaryDto> findEncountersByPatientIns(String ins);

    Optional<EncounterSummaryDto> findEncounterById(String encounterId);

    EncounterSummaryDto createEncounter(CreateEncounterRequest request, String hospitalId);

    /**
     * Attempts to close an Encounter in G4 (status = finished).
     * Returns true when G4 confirms closure, false if G4 write endpoint is not yet available or fails.
     */
    boolean closeEncounter(String encounterId);
}
