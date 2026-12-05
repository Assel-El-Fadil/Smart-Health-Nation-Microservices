package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.web.dto.fhir.FhirAllergyIntolerance;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AllergyIntoleranceMapper {

    public FhirAllergyIntolerance toFhir(Patient.Allergy allergy, String patientId) {
        List<FhirAllergyIntolerance.Reaction> reactions =
                (allergy.manifestation() != null || allergy.severity() != null)
                        ? List.of(new FhirAllergyIntolerance.Reaction(
                                allergy.manifestation() == null
                                        ? null
                                        : List.of(FhirTypes.CodeableConcept.of(null, null, allergy.manifestation())),
                                allergy.severity()))
                        : null;

        return new FhirAllergyIntolerance(
                "AllergyIntolerance",
                allergy.id(),
                allergy.status() == null ? null : FhirTypes.CodeableConcept.ofCode(allergy.status()),
                allergy.type(),
                allergy.criticality(),
                FhirTypes.CodeableConcept.of(null, null, allergy.substance()),
                FhirMappingSupport.patientRef(patientId),
                FhirMappingSupport.formatDate(allergy.recordedDate()),
                reactions);
    }
}
