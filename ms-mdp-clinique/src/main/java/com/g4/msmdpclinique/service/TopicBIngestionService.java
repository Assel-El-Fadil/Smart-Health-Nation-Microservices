package com.g4.msmdpclinique.service;

import com.g4.msmdpclinique.entity.AuditEvent;
import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.fhir.mapper.DischargeBundleMapper;
import com.g4.msmdpclinique.integration.kafka.DischargeAckProducer;
import com.g4.msmdpclinique.integration.kafka.TopicBMessageReader;
import com.g4.msmdpclinique.integration.kafka.TopicBRejected;
import com.g4.msmdpclinique.integration.minio.MinioStorageService;
import com.g4.msmdpclinique.repository.ConsultationRepository;
import com.g4.msmdpclinique.repository.PatientRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * Topic B: G5 sends a finalized discharge as a FHIR Bundle. The patient and the consultations are upserted, the
 * consume is audited, the dossier goes to Topic A when the patient consented, and G5 is told it succeeded.
 *
 * <p>The dossier is the one that holds the Bundle's INS; a new one takes the Bundle's patient id. What S4 owns is
 * never overwritten: the patient's {@code insurance} and {@code research_consent} (a new patient starts without
 * consent) and the {@code dispensations[]} of each prescription, written by Topic C. A Bundle is partial, so writes
 * are targeted {@code $set}s of the values it carries, never a save of the whole document: what it leaves out, and
 * what the entities do not map ({@code compte_rendu_history}), is kept. An {@code eventId} already applied is a
 * replay: nothing is written, audited or published, and the success is acknowledged again.
 */
@Service
public class TopicBIngestionService {

    /** The caller of every Topic B audit event is a G5 service, not a user (conventions.md §4). */
    static final String GROUP_E_PREFIX = "groupe-e.";
    static final String UNKNOWN_SOURCE = "unknown";
    static final String SCOPE = "dossier.sync";
    static final String REASON = "dossier_ingested";

    private static final Logger log = LoggerFactory.getLogger(TopicBIngestionService.class);

    private final TopicBMessageReader reader;
    private final ProcessedEventStore events;
    private final PatientRepository patients;
    private final ConsultationRepository consultations;
    private final MongoOperations mongo;
    private final MinioStorageService storage;
    private final AuditEventService audit;
    private final DossierPublicationService dossierPublication;
    private final DischargeAckProducer acks;

    public TopicBIngestionService(TopicBMessageReader reader, ProcessedEventStore events, PatientRepository patients,
                                  ConsultationRepository consultations, MongoOperations mongo,
                                  MinioStorageService storage, AuditEventService audit,
                                  DossierPublicationService dossierPublication, DischargeAckProducer acks) {
        this.reader = reader;
        this.events = events;
        this.patients = patients;
        this.consultations = consultations;
        this.mongo = mongo;
        this.storage = storage;
        this.audit = audit;
        this.dossierPublication = dossierPublication;
        this.acks = acks;
    }

    /**
     * @throws TopicBRejected when the message is refused for good (already audited)
     */
    public void ingest(String payload) {
        TopicBMessageReader.Finalized message;
        try {
            message = reader.read(payload);
        } catch (TopicBRejected rejected) {
            refused(rejected.source(), null);
            throw rejected;
        }
        if (events.seen(message.eventId())) {
            log.info("Topic B event {} already applied, ignored", message.eventId());
            acks.success(message.eventId(), message.dischargeId());
            return;
        }
        DischargeBundleMapper.Discharge discharge = message.discharge();
        Patient patient = discharge.patient();

        // Everything that can refuse the message is checked before the first write.
        String patientId = patients.findByIns(patient.ins()).map(Patient::id).orElse(null);
        if (patientId == null) {
            patientId = patient.id();
            if (patients.existsById(patientId)) {
                throw rejected(patientId, "L'identifiant du patient appartient à un dossier d'un autre INS.");
            }
        }
        Map<Consultation, Consultation> pending = new LinkedHashMap<>();
        for (Consultation incoming : discharge.consultations()) {
            Consultation stored = consultations.findById(incoming.id()).orElse(null);
            if (stored != null && !patientId.equals(stored.patientId())) {
                throw rejected(patientId, "La consultation " + incoming.id() + " appartient à un autre patient.");
            }
            pending.put(incoming, stored);
        }

        // The files first: their keys depend only on the message, so a retry writes the same ones again.
        List<Consultation> merged = new ArrayList<>();
        for (Map.Entry<Consultation, Consultation> next : pending.entrySet()) {
            Consultation incoming = next.getKey();
            List<DischargeBundleMapper.Attachment> files = discharge.attachments().stream()
                    .filter(file -> file.consultationId().equals(incoming.id())).toList();
            merged.add(merge(incoming, patientId, next.getValue(), attach(patientId, next.getValue(), files)));
        }

        boolean created = upsert(patientId, patient, discharge.active());
        merged.forEach(this::upsert);
        audit.record(created ? AuditEventService.ACTION_CREATE : AuditEventService.ACTION_UPDATE,
                AuditEventService.OUTCOME_SUCCESS, caller(null), null,
                new AuditEvent.EntityRef("Patient", patientId, patientId), SCOPE, REASON);
        events.mark(message.eventId());
        dossierPublication.publishIfConsented(patientId);
        acks.success(message.eventId(), message.dischargeId());
    }

    /**
     * The consultation's documents with the discharge's added, or null when it brings none. A document already
     * listed under the same id keeps a file S4 stored itself; only one that came from Topic B is replaced.
     */
    private List<Consultation.AttachedDocument> attach(String patientId, Consultation stored,
                                                       List<DischargeBundleMapper.Attachment> files) {
        if (files.isEmpty()) {
            return null;
        }
        Map<String, Consultation.AttachedDocument> documents = new LinkedHashMap<>();
        if (stored != null) {
            orEmpty(stored.attachedDocuments()).stream().filter(Objects::nonNull)
                    .forEach(document -> documents.put(document.id(), document));
        }
        for (DischargeBundleMapper.Attachment file : files) {
            Consultation.AttachedDocument existing = documents.get(file.id());
            String key = file.content() == null ? null : FileWriteService.keyPrefix(patientId, file.consultationId())
                    + "g5-" + file.id() + "." + file.format();
            if (existing != null && (key == null
                    || existing.storageKey() != null && !existing.storageKey().equals(key))) {
                continue;
            }
            if (key != null) {
                storage.store(key, new ByteArrayInputStream(file.content()), file.content().length,
                        file.contentType());
            }
            Instant uploadedAt = file.date() != null ? file.date()
                    : existing != null ? existing.uploadedAt() : Instant.now().truncatedTo(ChronoUnit.MILLIS);
            documents.put(file.id(), new Consultation.AttachedDocument(file.id(), file.type(), file.format(), key,
                    uploadedAt, null, file.description()));
        }
        return new ArrayList<>(documents.values());
    }

    /**
     * G5's consultation, with the dispensations Topic C stored: G5 does not write them. A null list is one the
     * message does not carry, and stays untouched.
     */
    private static Consultation merge(Consultation incoming, String patientId, Consultation stored,
                                      List<Consultation.AttachedDocument> documents) {
        List<Consultation.Prescription> prescriptions = null;
        if (incoming.prescriptions() != null) {
            Map<String, List<Consultation.Dispensation>> dispensed = new HashMap<>();
            Map<String, Consultation.Prescription> storedPrescriptions = new HashMap<>();
            if (stored != null && stored.prescriptions() != null) {
                for (Consultation.Prescription prescription : stored.prescriptions()) {
                    if (prescription != null && prescription.dispensations() != null
                            && !prescription.dispensations().isEmpty()) {
                        dispensed.put(prescription.id(), prescription.dispensations());
                        storedPrescriptions.put(prescription.id(), prescription);
                    }
                }
            }
            prescriptions = new ArrayList<>();
            for (Consultation.Prescription prescription : incoming.prescriptions()) {
                if (prescription != null) {
                    prescriptions.add(prescription.withDispensations(dispensed.remove(prescription.id())));
                    storedPrescriptions.remove(prescription.id());
                }
            }
            // A prescription G5 left out is gone, unless it holds a dispensation: that history is kept.
            prescriptions.addAll(storedPrescriptions.values());
        }
        return new Consultation(incoming.id(), patientId, incoming.status(), incoming.encounterClass(),
                incoming.type(), incoming.motif(), incoming.startDate(), incoming.endDate(), incoming.doctor(),
                incoming.organization(), incoming.observations(), incoming.diagnoses(), incoming.procedures(),
                prescriptions, incoming.compteRendu(), documents);
    }

    /** Sets what the Bundle carries. Insurance and consent are left alone; a new patient starts without consent. */
    private boolean upsert(String patientId, Patient patient, Boolean active) {
        Update update = new Update()
                .set("ins", patient.ins())
                .setOnInsert("researchConsent", new Patient.ResearchConsent(false, Instant.now(), "system"))
                .setOnInsert("allergies", List.of())
                .setOnInsert("conditions", List.of());
        if (active != null) {
            update.set("active", active);
        } else {
            update.setOnInsert("active", true);
        }
        setIfPresent(update, "cin", patient.cin());
        setIfPresent(update, "nom", patient.nom());
        setIfPresent(update, "prenom", patient.prenom());
        setIfPresent(update, "gender", patient.gender());
        setIfPresent(update, "birthDate", patient.birthDate());
        setIfPresent(update, "address", patient.address());
        setIfPresent(update, "ville", patient.ville());
        setIfPresent(update, "phoneNumber", patient.phoneNumber());
        setIfPresent(update, "email", patient.email());
        return mongo.upsert(Query.query(where("_id").is(patientId)), update, Patient.class)
                .getUpsertedId() != null;
    }

    /** Sets what the Bundle carries, so what it leaves out and what the entity does not map stays. */
    private void upsert(Consultation consultation) {
        Update update = new Update()
                .set("patientId", consultation.patientId())
                .set("status", consultation.status())
                .set("encounterClass", consultation.encounterClass());
        setIfPresent(update, "type", consultation.type());
        setIfPresent(update, "motif", consultation.motif());
        setIfPresent(update, "startDate", consultation.startDate());
        setIfPresent(update, "endDate", consultation.endDate());
        setIfPresent(update, "doctor", consultation.doctor());
        setIfPresent(update, "organization", consultation.organization());
        setIfPresent(update, "compteRendu", consultation.compteRendu());
        setList(update, "observations", consultation.observations());
        setList(update, "diagnoses", consultation.diagnoses());
        setList(update, "procedures", consultation.procedures());
        setList(update, "prescriptions", consultation.prescriptions());
        setList(update, "attachedDocuments", consultation.attachedDocuments());
        mongo.upsert(Query.query(where("_id").is(consultation.id())), update, Consultation.class);
    }

    private static void setIfPresent(Update update, String field, Object value) {
        if (value != null) {
            update.set(field, value);
        }
    }

    /** A new consultation starts with an empty list, as the write endpoints create it. */
    private static void setList(Update update, String field, List<?> values) {
        if (values != null) {
            update.set(field, values);
        } else {
            update.setOnInsert(field, List.of());
        }
    }

    private TopicBRejected rejected(String patientId, String message) {
        refused(null, patientId);
        return new TopicBRejected(null, message);
    }

    /** {@code patientId} is null when the message could not even be read. */
    private void refused(String source, String patientId) {
        audit.record(AuditEventService.ACTION_UPDATE, AuditEventService.OUTCOME_REFUSED, caller(source), null,
                new AuditEvent.EntityRef("Patient", null, patientId), SCOPE, TopicBRejected.INVALID_EVENT);
    }

    /** The service the message declares, not a verified one. */
    private static AuthenticatedUser caller(String source) {
        String name = source == null || source.isBlank() ? UNKNOWN_SOURCE : source;
        return new AuthenticatedUser("system", null, GROUP_E_PREFIX + name, null, null, null, List.of(), null);
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
