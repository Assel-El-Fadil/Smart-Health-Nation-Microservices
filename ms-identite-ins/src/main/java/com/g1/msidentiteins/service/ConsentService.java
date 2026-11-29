package com.g1.msidentiteins.service;

import com.g1.msidentiteins.entity.ConsentRecord;
import com.g1.msidentiteins.entity.ConsentSource;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.repository.ConsentRecordRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.security.ActorContext;
import com.g1.msidentiteins.web.ApiException;
import com.g1.msidentiteins.web.dto.ConsentResponse;
import com.g1.msidentiteins.web.dto.ConsentUpdateRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * G1 fallback registry for Loi 09-08 patient consent (care & AI training).
 */
@Service
public class ConsentService {

    private final ConsentRecordRepository consentRecordRepository;
    private final PatientRepository patientRepository;

    public ConsentService(
            ConsentRecordRepository consentRecordRepository,
            PatientRepository patientRepository) {
        this.consentRecordRepository = consentRecordRepository;
        this.patientRepository = patientRepository;
    }

    @Transactional(readOnly = true)
    public ConsentResponse getConsent(String rawIns, ActorContext actor) {
        String ins = normalizeAndVerifyAccessForRead(rawIns, actor);
        Patient patient = resolveActivePatient(ins);
        String effectiveIns = patient.getIns();

        return consentRecordRepository.findById(effectiveIns)
                .map(this::toResponse)
                .orElseGet(() -> new ConsentResponse(
                        effectiveIns,
                        true,
                        false,
                        ConsentSource.G1_FALLBACK,
                        "SYSTEM_DEFAULT",
                        Instant.now()
                ));
    }

    @Transactional
    public ConsentResponse updateConsent(String rawIns, ConsentUpdateRequest request, ActorContext actor) {
        String ins = normalizeAndVerifyAccessForWrite(rawIns, actor);
        Patient patient = patientRepository.findByIns(ins)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INS_NOT_FOUND",
                        "Patient introuvable pour INS : " + ins));

        if (patient.getStatut() == IdentityStatus.FUSIONNEE && patient.getMergedIntoIns() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "INS_MERGED",
                    "Identité fusionnée. Veuillez mettre à jour le consentement sur l'INS maître : "
                            + patient.getMergedIntoIns());
        }

        ConsentRecord record = consentRecordRepository.findById(ins).orElseGet(ConsentRecord::new);
        record.setIns(ins);
        record.setCareAllowed(Boolean.TRUE.equals(request.careAllowed()));
        record.setAiTrainingAllowed(Boolean.TRUE.equals(request.aiTrainingAllowed()));
        record.setSource(ConsentSource.G1_FALLBACK);
        record.setUpdatedBy(actor.displayName());
        record.setUpdatedAt(Instant.now());

        ConsentRecord saved = consentRecordRepository.save(record);
        return toResponse(saved);
    }

    private Patient resolveActivePatient(String ins) {
        Patient patient = patientRepository.findByIns(ins)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INS_NOT_FOUND",
                        "Patient introuvable pour INS : " + ins));
        if (patient.getStatut() == IdentityStatus.FUSIONNEE && patient.getMergedIntoIns() != null) {
            return patientRepository.findByIns(patient.getMergedIntoIns()).orElse(patient);
        }
        return patient;
    }

    private String normalizeAndVerifyAccessForRead(String rawIns, ActorContext actor) {
        if (actor == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise.");
        }
        String ins = rawIns == null ? "" : rawIns.trim();
        if (ins.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INS", "INS invalide.");
        }
        if (actor.isPatient()) {
            if (actor.actorIns() == null || !actor.actorIns().trim().equals(ins)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Un patient ne peut consulter que son propre consentement.");
            }
        }
        return ins;
    }

    private String normalizeAndVerifyAccessForWrite(String rawIns, ActorContext actor) {
        if (actor == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise.");
        }
        String ins = rawIns == null ? "" : rawIns.trim();
        if (ins.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INS", "INS invalide.");
        }
        Role r = actor.role();
        if (r == Role.PATIENT) {
            if (actor.actorIns() == null || !actor.actorIns().trim().equals(ins)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Un patient ne peut modifier que son propre consentement.");
            }
            return ins;
        }
        if (r == Role.RECEPTIONNISTE) {
            return ins;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "Seuls le patient concerné ou le réceptionniste peuvent modifier le consentement.");
    }

    private ConsentResponse toResponse(ConsentRecord record) {
        return new ConsentResponse(
                record.getIns(),
                record.isCareAllowed(),
                record.isAiTrainingAllowed(),
                record.getSource(),
                record.getUpdatedBy(),
                record.getUpdatedAt()
        );
    }
}
