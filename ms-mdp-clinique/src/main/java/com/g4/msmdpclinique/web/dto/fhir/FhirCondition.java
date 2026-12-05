package com.g4.msmdpclinique.web.dto.fhir;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FhirCondition(
        String resourceType,
        String id,
        FhirTypes.CodeableConcept clinicalStatus,
        FhirTypes.CodeableConcept code,
        FhirTypes.Reference subject,
        String onsetDateTime) {
}
