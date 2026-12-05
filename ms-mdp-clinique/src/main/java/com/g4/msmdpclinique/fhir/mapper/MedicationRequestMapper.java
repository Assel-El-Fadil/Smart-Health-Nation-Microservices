package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.dto.fhir.FhirMedicationRequest;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MedicationRequestMapper {

    public FhirMedicationRequest toFhir(Consultation.Prescription prescription, String patientId,
                                        String encounterId, String authoredOn, String doctorInpe) {
        FhirMedicationRequest.ValidityPeriod validity =
                (prescription.validityStart() != null || prescription.validityEnd() != null)
                        ? new FhirMedicationRequest.ValidityPeriod(
                                FhirMappingSupport.formatDate(prescription.validityStart()),
                                FhirMappingSupport.formatDate(prescription.validityEnd()))
                        : null;

        FhirTypes.Quantity qty = prescription.quantite() != null
                ? new FhirTypes.Quantity(prescription.quantite(), prescription.unite())
                : null;

        // TODO: map prescription.dureeTraitement() -> new FhirTypes.Quantity(duree.doubleValue(), "jours") once Consultation.Prescription adds dureeTraitement
        FhirTypes.Quantity expectedSupplyDuration = null;

        FhirMedicationRequest.DispenseRequest dispenseRequest =
                (validity != null || prescription.repeats() != null || qty != null || expectedSupplyDuration != null)
                        ? new FhirMedicationRequest.DispenseRequest(validity, prescription.repeats(), qty, expectedSupplyDuration)
                        : null;

        FhirTypes.CodeableConcept medication = prescription.atcCode() == null
                ? FhirTypes.CodeableConcept.of(null, null, prescription.medicament())
                : new FhirTypes.CodeableConcept(
                        List.of(new FhirTypes.Coding("http://www.whocc.no/atc", prescription.atcCode(), null)),
                        prescription.medicament());

        return new FhirMedicationRequest(
                "MedicationRequest",
                prescription.id(),
                prescription.status(),
                "order",
                medication,
                FhirMappingSupport.patientRef(patientId),
                FhirMappingSupport.encounterRef(encounterId),
                authoredOn,
                doctorInpe == null ? null : FhirTypes.Reference.of("Practitioner/" + doctorInpe),
                prescription.posologie() == null ? null : List.of(new FhirMedicationRequest.Dosage(prescription.posologie())),
                dispenseRequest);
    }
}
