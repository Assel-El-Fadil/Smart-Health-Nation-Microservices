package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.dto.fhir.FhirMedicationDispense;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MedicationDispenseMapper {

    public FhirMedicationDispense toFhir(Consultation.Dispensation dispensation, String patientId,
                                         String prescriptionId) {
        List<FhirMedicationDispense.Performer> performers =
                dispensation.pharmacie() != null && dispensation.pharmacie().id() != null
                        ? List.of(new FhirMedicationDispense.Performer(
                                FhirTypes.Reference.of("Organization/" + dispensation.pharmacie().id())))
                        : null;

        return new FhirMedicationDispense(
                "MedicationDispense",
                dispensation.id(),
                dispensation.status(),
                FhirMappingSupport.patientRef(patientId),
                prescriptionId == null ? null : List.of(FhirTypes.Reference.of("MedicationRequest/" + prescriptionId)),
                performers,
                FhirMappingSupport.formatInstant(dispensation.whenHandedOver()),
                dispensation.quantity() == null ? null : new FhirTypes.Quantity(dispensation.quantity(), null),
                dispensation.daysSupply() == null ? null : new FhirTypes.Quantity(dispensation.daysSupply().doubleValue(), "d"));
    }
}
