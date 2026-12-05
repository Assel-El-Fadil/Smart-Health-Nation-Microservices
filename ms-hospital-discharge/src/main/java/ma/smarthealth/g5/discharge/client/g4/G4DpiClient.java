package ma.smarthealth.g5.discharge.client.g4;
import ma.smarthealth.g5.discharge.client.g4.dto.*;
import ma.smarthealth.g5.discharge.dto.request.*;
import java.util.List;
/** Internal contract only; G4 endpoints and payloads remain unconfirmed. */
public interface G4DpiClient {
    G4PatientDto getPatientByIns(String patientIns);
    G4EncounterDto getEncounterById(String encounterId);
    G4ClinicalSummaryDto getClinicalSummary(String encounterId);
    List<G4DocumentReferenceDto> getDocuments(String encounterId);
    G4DocumentReferenceDto getDocument(String encounterId, String documentId);
    G4DocumentReferenceDto saveDischargeReport(String encounterId, DischargeReportRequest request);
    G4DocumentReferenceDto saveDischargePrescription(String encounterId, DischargePrescriptionRequest request);
    G4DocumentReferenceDto saveDischargeInstructions(String encounterId, DischargeInstructionsRequest request);
}

