package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.dto.fhir.FhirComposition;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class CompositionMapper {

    public Optional<FhirComposition> toFhir(Consultation consultation) {
        Consultation.CompteRendu cr = consultation.compteRendu();
        if (cr == null) {
            return Optional.empty();
        }
        List<FhirTypes.Reference> authors = cr.validatedBy() != null && cr.validatedBy().inpe() != null
                ? List.of(new FhirTypes.Reference("Practitioner/" + cr.validatedBy().inpe(), cr.validatedBy().nom()))
                : null;

        List<FhirComposition.Section> sections = cr.sections() == null ? List.of() :
                cr.sections().stream()
                        .map(s -> new FhirComposition.Section(
                                s.title(),
                                s.code() == null ? null : FhirTypes.CodeableConcept.ofCode(s.code()),
                                new FhirComposition.Narrative("generated", s.text())))
                        .toList();

        return Optional.of(new FhirComposition(
                "Composition",
                "comp-" + FhirMappingSupport.compactId(consultation.id()),
                cr.status(),
                cr.type() == null ? null : new FhirTypes.CodeableConcept(
                        List.of(new FhirTypes.Coding("http://loinc.org", cr.type(), null)), null),
                FhirMappingSupport.patientRef(consultation.patientId()),
                FhirMappingSupport.encounterRef(consultation.id()),
                FhirMappingSupport.formatInstant(cr.validatedAt()),
                authors,
                cr.title(),
                sections));
    }
}
