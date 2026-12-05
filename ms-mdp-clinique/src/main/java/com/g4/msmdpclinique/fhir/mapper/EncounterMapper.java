package com.g4.msmdpclinique.fhir.mapper;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.web.BadRequestException;
import com.g4.msmdpclinique.web.dto.fhir.FhirEncounter;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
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

    public FhirEncounter toFhir(Consultation consultation) {
        if (consultation == null) {
            throw new IllegalArgumentException("consultation ne peut pas être null");
        }
        FhirEncounter.Coding encounterClass = consultation.encounterClass() == null
                ? null
                : new FhirEncounter.Coding(null, consultation.encounterClass(), null);
        List<FhirEncounter.CodeableConcept> type = consultation.type() == null
                ? null
                : List.of(new FhirEncounter.CodeableConcept(consultation.type()));
        FhirEncounter.Reference subject = consultation.patientId() == null
                ? null
                : new FhirEncounter.Reference("Patient/" + consultation.patientId());
        List<FhirEncounter.Participant> participants =
                consultation.doctor() != null && consultation.doctor().inpe() != null
                        ? List.of(new FhirEncounter.Participant(
                                new FhirEncounter.Reference("Practitioner/" + consultation.doctor().inpe())))
                        : null;
        FhirEncounter.Period period = (consultation.startDate() == null && consultation.endDate() == null)
                ? null
                : new FhirEncounter.Period(
                        formatInstant(consultation.startDate()),
                        formatInstant(consultation.endDate()));
        List<FhirEncounter.CodeableConcept> reasonCode = consultation.motif() == null
                ? null
                : List.of(new FhirEncounter.CodeableConcept(consultation.motif()));
        FhirEncounter.Reference serviceProvider =
                consultation.organization() != null && consultation.organization().id() != null
                        ? new FhirEncounter.Reference("Organization/" + consultation.organization().id())
                        : null;

        return new FhirEncounter(
                "Encounter",
                consultation.id(),
                consultation.status(),
                encounterClass,
                type,
                subject,
                participants,
                period,
                reasonCode,
                serviceProvider);
    }

    private static String formatInstant(Instant instant) {
        return instant == null ? null : DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(instant.atOffset(ZoneOffset.UTC));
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
