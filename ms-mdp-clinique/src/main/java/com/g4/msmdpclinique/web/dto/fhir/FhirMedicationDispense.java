package com.g4.msmdpclinique.web.dto.fhir;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FhirMedicationDispense(
        String resourceType,
        String id,
        String status,
        FhirTypes.CodeableConcept medicationCodeableConcept,
        FhirTypes.Reference subject,
        List<FhirTypes.Reference> authorizingPrescription,
        List<Performer> performer,
        String whenHandedOver,
        FhirTypes.Quantity quantity,
        FhirTypes.Quantity daysSupply) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Performer(FhirTypes.Reference actor) {
    }
}
