package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.dto.fhir.FhirDocumentReference;
import com.g4.msmdpclinique.web.dto.fhir.FhirTypes;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DocumentReferenceMapper {

    public FhirDocumentReference toFhir(Consultation.AttachedDocument document, String patientId, String encounterId) {
        List<FhirTypes.Reference> authors = document.uploadedBy() == null
                ? null
                : List.of(FhirTypes.Reference.of(authorReference(document.uploadedBy())));

        return new FhirDocumentReference(
                "DocumentReference",
                document.id(),
                "current",
                FhirTypes.CodeableConcept.ofCode(document.type()),
                FhirMappingSupport.patientRef(patientId),
                FhirMappingSupport.formatInstant(document.uploadedAt()),
                authors,
                document.description(),
                List.of(new FhirDocumentReference.Content(new FhirTypes.Attachment(
                        FhirMappingSupport.mimeTypeForFormat(document.format()),
                        "/fhir/v1/mdp/files/" + document.storageKey(),
                        document.description()))),
                encounterId == null
                        ? null
                        : new FhirDocumentReference.Context(List.of(FhirMappingSupport.encounterRef(encounterId))));
    }

    private static String authorReference(String uploadedBy) {
        return uploadedBy.startsWith("INPE") ? "Practitioner/" + uploadedBy : "Organization/" + uploadedBy;
    }
}
