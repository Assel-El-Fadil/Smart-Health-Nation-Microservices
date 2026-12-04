package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.BadRequestException;
import com.g4.msmdpclinique.web.dto.fhir.FhirEncounter;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** FHIR Encounter to the internal Consultation. The read direction belongs here too. */
@Component
public class EncounterMapper {

    /** A new encounter has no doctor yet, so it cannot already be finished or cancelled. */
    private static final Set<String> STATUSES_ON_CREATE = Set.of("planned", "arrived", "in-progress");
    private static final Set<String> CLASSES = Set.of("AMB", "IMP", "EMER");
    private static final Pattern PATIENT = Pattern.compile("Patient/([A-Za-z0-9.-]{1,64})");
    private static final Pattern ORGANIZATION = Pattern.compile("Organization/([A-Za-z0-9.-]{1,64})");

    public String patientId(FhirEncounter encounter) {
        return referencedId(encounter.subject(), PATIENT, "subject.reference", "Patient/{id}");
    }

    public String organizationId(FhirEncounter encounter) {
        return referencedId(encounter.serviceProvider(), ORGANIZATION, "serviceProvider.reference",
                "Organization/{id}");
    }

    /** The result has no id yet, and no doctor: a doctor is assigned by a later PATCH. */
    public Consultation fromFhir(FhirEncounter encounter, Consultation.Organization organization) {
        if (!"Encounter".equals(encounter.resourceType())) {
            throw new BadRequestException("resourceType doit valoir « Encounter ».");
        }
        if (encounter.participant() != null && !encounter.participant().isEmpty()) {
            throw new BadRequestException(
                    "participant n'est pas accepté à la création : le médecin est associé par PATCH.");
        }
        if (encounter.status() == null || !STATUSES_ON_CREATE.contains(encounter.status())) {
            throw new BadRequestException("status doit valoir planned, arrived ou in-progress à la création.");
        }
        String encounterClass = encounter.encounterClass() == null ? null : encounter.encounterClass().code();
        if (encounterClass == null || !CLASSES.contains(encounterClass)) {
            throw new BadRequestException("class.code doit valoir AMB, IMP ou EMER.");
        }
        if (encounter.period() == null || encounter.period().start() == null) {
            throw new BadRequestException("period.start est obligatoire.");
        }
        Instant start = instant(encounter.period().start(), "period.start");
        Instant end = encounter.period().end() == null ? null : instant(encounter.period().end(), "period.end");
        if (end != null && end.isBefore(start)) {
            throw new BadRequestException("period.end ne peut pas précéder period.start.");
        }
        return new Consultation(null, patientId(encounter), encounter.status(), encounterClass,
                firstText(encounter.type()), firstText(encounter.reasonCode()), start, end, null, organization,
                List.of(), List.of(), List.of(), List.of(), null, List.of());
    }

    private static String referencedId(FhirEncounter.Reference reference, Pattern pattern, String field,
                                       String expected) {
        String value = reference == null ? null : reference.reference();
        Matcher matcher = value == null ? null : pattern.matcher(value);
        if (matcher == null || !matcher.matches()) {
            throw new BadRequestException("%s est obligatoire, au format %s.".formatted(field, expected));
        }
        return matcher.group(1);
    }

    private static Instant instant(String value, String field) {
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException e) {
            throw new BadRequestException(field + " doit être une date-heure ISO-8601 avec fuseau.");
        }
    }

    private static String firstText(List<FhirEncounter.CodeableConcept> concepts) {
        return concepts == null || concepts.isEmpty() || concepts.get(0) == null ? null : concepts.get(0).text();
    }
}
