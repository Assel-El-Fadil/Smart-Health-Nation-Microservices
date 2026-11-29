package com.g1.msidentiteins.service;

import com.g1.msidentiteins.entity.IdentityMergeLog;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.MergeAction;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.repository.IdentityMergeLogRepository;
import com.g1.msidentiteins.repository.LocalIdentifierRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.security.ActorContext;
import com.g1.msidentiteins.web.ApiException;
import com.g1.msidentiteins.web.dto.IppRef;
import com.g1.msidentiteins.web.dto.MergeRequest;
import com.g1.msidentiteins.web.dto.MergeResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Handles MPI identity lifecycle operations (merge and split) with audit log and idempotency.
 */
@Service
public class IdentityLifecycleService {

    private static final String IPP_SEPARATOR = ";";
    private static final String FIELD_SEPARATOR = "|";

    private final PatientRepository patientRepository;
    private final LocalIdentifierRepository localIdentifierRepository;
    private final IdentityMergeLogRepository mergeLogRepository;

    public IdentityLifecycleService(
            PatientRepository patientRepository,
            LocalIdentifierRepository localIdentifierRepository,
            IdentityMergeLogRepository mergeLogRepository) {
        this.patientRepository = patientRepository;
        this.localIdentifierRepository = localIdentifierRepository;
        this.mergeLogRepository = mergeLogRepository;
    }

    @Transactional
    public MergeResponse mergeOrSplit(MergeRequest request, ActorContext actor) {
        requireIdentityVigilanceRole(actor);

        String sourceIns = request.sourceIns().trim();
        String targetIns = request.targetIns().trim();
        String motif = request.motif().trim();

        if (sourceIns.equals(targetIns)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SAME_INS",
                    "source_ins et target_ins doivent être distincts.");
        }

        Patient source = patientRepository.findByIns(sourceIns)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SOURCE_INS_NOT_FOUND",
                        "Identité source introuvable : " + sourceIns));
        Patient target = patientRepository.findByIns(targetIns)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TARGET_INS_NOT_FOUND",
                        "Identité cible introuvable : " + targetIns));

        MergeAction action = request.effectiveAction();
        return action == MergeAction.MERGE
                ? executeMerge(source, target, motif, actor)
                : executeSplit(source, target, motif, actor);
    }

    @Transactional(readOnly = true)
    public List<IdentityMergeLog> getHistory(String ins) {
        if (ins == null || ins.isBlank()) {
            return mergeLogRepository.findAll();
        }
        String trimmed = ins.trim();
        return mergeLogRepository.findBySourceInsOrTargetInsOrderByCreatedAtDesc(trimmed, trimmed);
    }

    private MergeResponse executeMerge(Patient source, Patient target, String motif, ActorContext actor) {
        String sourceIns = source.getIns();
        String targetIns = target.getIns();

        // Idempotent replay when source is already merged into the exact same target
        if (source.getStatut() == IdentityStatus.FUSIONNEE
                && targetIns.equals(source.getMergedIntoIns())) {
            Optional<IdentityMergeLog> lastMerge = mergeLogRepository
                    .findFirstBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
                            sourceIns, targetIns, MergeAction.MERGE);
            List<IppRef> priorIpps = lastMerge
                    .map(log -> deserializeIpps(log.getTransferredIpps()))
                    .orElse(List.of());
            return new MergeResponse(
                    MergeAction.MERGE,
                    sourceIns,
                    targetIns,
                    source.getStatut(),
                    source.getMergedIntoIns(),
                    priorIpps,
                    true,
                    lastMerge.map(IdentityMergeLog::getMotif).orElse(motif),
                    lastMerge.map(IdentityMergeLog::getActeur).orElse(actor.displayName()),
                    lastMerge.map(IdentityMergeLog::getCreatedAt).orElse(Instant.now())
            );
        }

        if (source.getStatut() == IdentityStatus.FUSIONNEE) {
            throw new ApiException(HttpStatus.CONFLICT, "SOURCE_ALREADY_MERGED",
                    "L'identité source est déjà fusionnée vers : " + source.getMergedIntoIns());
        }
        if (target.getStatut() == IdentityStatus.FUSIONNEE) {
            throw new ApiException(HttpStatus.CONFLICT, "TARGET_IS_MERGED",
                    "L'identité cible est inactive (fusionnée vers " + target.getMergedIntoIns() + ").");
        }

        List<LocalIdentifier> sourceIpps = localIdentifierRepository.findByPatient(source);
        List<IppRef> transferred = new ArrayList<>();
        for (LocalIdentifier li : sourceIpps) {
            li.setPatient(target);
            localIdentifierRepository.save(li);
            transferred.add(new IppRef(li.getEstablishmentCode(), li.getIpp()));
        }

        source.setStatut(IdentityStatus.FUSIONNEE);
        source.setMergedIntoIns(targetIns);
        patientRepository.save(source);

        IdentityMergeLog log = new IdentityMergeLog();
        log.setAction(MergeAction.MERGE);
        log.setSourceIns(sourceIns);
        log.setTargetIns(targetIns);
        log.setMotif(motif);
        log.setActeur(actor.displayName());
        log.setTransferredIpps(serializeIpps(transferred));
        log.setCreatedAt(Instant.now());
        mergeLogRepository.save(log);

        return new MergeResponse(
                MergeAction.MERGE,
                sourceIns,
                targetIns,
                source.getStatut(),
                source.getMergedIntoIns(),
                transferred,
                false,
                motif,
                log.getActeur(),
                log.getCreatedAt()
        );
    }

    private MergeResponse executeSplit(Patient source, Patient target, String motif, ActorContext actor) {
        String sourceIns = source.getIns();
        String targetIns = target.getIns();

        if (source.getStatut() != IdentityStatus.FUSIONNEE) {
            Optional<IdentityMergeLog> lastSplit = mergeLogRepository
                    .findFirstBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
                            sourceIns, targetIns, MergeAction.SPLIT);
            Optional<IdentityMergeLog> lastMerge = mergeLogRepository
                    .findFirstBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
                            sourceIns, targetIns, MergeAction.MERGE);

            if (lastSplit.isPresent() && (lastMerge.isEmpty()
                    || !lastMerge.get().getCreatedAt().isAfter(lastSplit.get().getCreatedAt()))) {
                return new MergeResponse(
                        MergeAction.SPLIT,
                        sourceIns,
                        targetIns,
                        source.getStatut(),
                        null,
                        deserializeIpps(lastSplit.get().getTransferredIpps()),
                        true,
                        lastSplit.get().getMotif(),
                        lastSplit.get().getActeur(),
                        lastSplit.get().getCreatedAt()
                );
            }
            throw new ApiException(HttpStatus.CONFLICT, "SOURCE_NOT_MERGED",
                    "L'identité source n'est pas actuellement fusionnée.");
        }

        if (!targetIns.equals(source.getMergedIntoIns())) {
            throw new ApiException(HttpStatus.CONFLICT, "MERGE_TARGET_MISMATCH",
                    "L'identité source est fusionnée vers " + source.getMergedIntoIns()
                            + " et non vers " + targetIns + ".");
        }

        Optional<IdentityMergeLog> lastMerge = mergeLogRepository
                .findFirstBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
                        sourceIns, targetIns, MergeAction.MERGE);

        List<IppRef> ippsToRestore = lastMerge
                .map(log -> deserializeIpps(log.getTransferredIpps()))
                .orElse(List.of());

        List<IppRef> restored = new ArrayList<>();
        for (IppRef ref : ippsToRestore) {
            localIdentifierRepository.findByEstablishmentCodeAndIpp(ref.establishmentCode(), ref.ipp())
                    .filter(li -> li.getPatient().getId().equals(target.getId()))
                    .ifPresent(li -> {
                        li.setPatient(source);
                        localIdentifierRepository.save(li);
                        restored.add(ref);
                    });
        }

        IdentityStatus restoredStatus = (source.getCnie() != null && !source.getCnie().isBlank())
                ? IdentityStatus.QUALIFIEE
                : IdentityStatus.PROVISOIRE;
        source.setStatut(restoredStatus);
        source.setMergedIntoIns(null);
        patientRepository.save(source);

        IdentityMergeLog splitLog = new IdentityMergeLog();
        splitLog.setAction(MergeAction.SPLIT);
        splitLog.setSourceIns(sourceIns);
        splitLog.setTargetIns(targetIns);
        splitLog.setMotif(motif);
        splitLog.setActeur(actor.displayName());
        splitLog.setTransferredIpps(serializeIpps(restored));
        splitLog.setCreatedAt(Instant.now());
        mergeLogRepository.save(splitLog);

        return new MergeResponse(
                MergeAction.SPLIT,
                sourceIns,
                targetIns,
                source.getStatut(),
                null,
                restored,
                false,
                motif,
                splitLog.getActeur(),
                splitLog.getCreatedAt()
        );
    }

    private void requireIdentityVigilanceRole(ActorContext actor) {
        if (actor == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise.");
        }
        Role r = actor.role();
        if (r != Role.RECEPTIONNISTE && r != Role.AGENT_AMO && r != Role.AGENT_AGENCE) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Seuls RECEPTIONNISTE, AGENT_AMO ou AGENT_AGENCE peuvent fusionner ou séparer des identités.");
        }
    }

    private String serializeIpps(List<IppRef> ipps) {
        return ipps.stream()
                .map(ref -> ref.establishmentCode() + FIELD_SEPARATOR + ref.ipp())
                .collect(Collectors.joining(IPP_SEPARATOR));
    }

    private List<IppRef> deserializeIpps(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(IPP_SEPARATOR))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(token -> {
                    int idx = token.indexOf(FIELD_SEPARATOR);
                    if (idx < 0) {
                        return new IppRef("UNKNOWN", token);
                    }
                    return new IppRef(token.substring(0, idx), token.substring(idx + 1));
                })
                .toList();
    }
}
