package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.web.dto.fhir.FhirCondition;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ConditionMapper {

    public FhirCondition toFhir(Patient.PatientCondition condition, String patientId) {
        FhirTypes.CodeableConcept code = condition.code() == null
                ? FhirTypes.CodeableConcept.of(null, null, condition.text())
                : new FhirTypes.CodeableConcept(
                        List.of(new FhirTypes.Coding(systemFor(condition.code()), condition.code(), null)),
                        condition.text());
        return new FhirCondition(
                "Condition",
                condition.id(),
                condition.status() == null ? null : FhirTypes.CodeableConcept.ofCode(condition.status()),
                code,
                FhirMappingSupport.patientRef(patientId),
                FhirMappingSupport.formatDate(condition.onsetDate()));
    }

    private static String systemFor(String code) {
        return code.chars().allMatch(Character::isDigit)
                ? "http://snomed.info/sct"
                : "http://hl7.org/fhir/sid/icd-10";
    }
}
