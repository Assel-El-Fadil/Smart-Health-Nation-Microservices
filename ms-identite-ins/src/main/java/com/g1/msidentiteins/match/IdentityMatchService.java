package com.g1.msidentiteins.match;

import com.g1.msidentiteins.config.IdentityMatchProperties;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.LocalIdentifierRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Identity matching for hospitals (LOT 2, {@code POST /api/v1/ins/match}): finds the national identity of a
 * patient, attaching the hospital's IPP to it when needed.
 * <ol>
 *     <li>Deterministic: by INS (following merges, at most 3 hops), CNIE or {@code etablissement + IPP};</li>
 *     <li>otherwise probabilistic: candidates with the same sex and a close birth date are scored on name
 *     (35 %), first name (25 %), birth date (30 %) and sex (10 %); a unique score above
 *     {@code identity.match.certain} is a match, scores above {@code identity.match.possible} are proposed, and
 *     candidates closer than {@code identity.match.ambiguity-gap} make the answer ambiguous.</li>
 * </ol>
 * Stronger identities (QUALIFIEE, then VALIDEE, then PROVISOIRE) win ties; merged identities are never
 * returned. Thresholds: {@link com.g1.msidentiteins.config.IdentityMatchProperties}.
 */
@Service
public class IdentityMatchService {

    private static final int MAX_MERGE_HOPS = 3;

    private static final double W_NOM = 0.35d;
    private static final double W_PRENOM = 0.25d;
    private static final double W_DATE = 0.30d;
    private static final double W_SEXE = 0.10d;

    private final PatientRepository patientRepository;
    private final LocalIdentifierRepository localIdentifierRepository;
    private final IdentityMatchProperties properties;

    public IdentityMatchService(PatientRepository patientRepository,
                                LocalIdentifierRepository localIdentifierRepository,
                                IdentityMatchProperties properties) {
        this.patientRepository = patientRepository;
        this.localIdentifierRepository = localIdentifierRepository;
        this.properties = properties;
    }

    @Transactional
    public MatchDecision match(MatchCriteria criteria) {
        MatchCriteria c = normalize(criteria);

        DeterministicResult deterministic = resolveDeterministic(c);
        if (deterministic.decision != null) {
            return deterministic.decision;
        }

        Patient selected = deterministic.patient;
        String deterministicStatus = deterministic.status;

        if (selected != null) {
            MatchDecision attachment = attachIppIfNeeded(selected, deterministicStatus, c);
            if (attachment != null) {
                return attachment;
            }
            Patient resolved = reload(selected);
            return new MatchDecision(deterministicStatus, 1.0d, resolved, List.of(), null);
        }

        return probabilistic(c);
    }

    private MatchCriteria normalize(MatchCriteria raw) {
        if (raw == null) {
            return new MatchCriteria(null, null, null, null, null, null, null, null);
        }
        return new MatchCriteria(
                norm(raw.ins()),
                norm(raw.cnie()),
                trim(raw.nom()),
                trim(raw.prenom()),
                raw.dateNaissance(),
                norm(raw.sexe()),
                norm(raw.establishmentCode()),
                norm(raw.ipp()));
    }

    private String norm(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }

    private String trim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private DeterministicResult resolveDeterministic(MatchCriteria c) {
        Patient selected = null;
        String status = null;

        if (c.ins() != null) {
            Optional<Patient> byIns = patientRepository.findByIns(c.ins());
            if (byIns.isPresent()) {
                ResolvedMerge resolved = resolveMerged(byIns.get());
                if (resolved.cycle) {
                    return DeterministicResult.decision(new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_CYCLE"));
                }
                selected = resolved.patient;
                status = "MATCH_DETERMINISTE_INS";
            }
        }

        if (c.cnie() != null) {
            List<Patient> cnieCandidates = patientRepository.findAllByCnie(c.cnie());
            if (cnieCandidates.isEmpty()) {
                cnieCandidates = patientRepository.findAllByCnieIgnoreCase(c.cnie());
            }
            if (!cnieCandidates.isEmpty()) {
                Patient cniePatient = disambiguateCnie(cnieCandidates, c);
                if (cniePatient == null) {
                    List<MatchDecision.Candidate> candidates = toCandidates(cnieCandidates, 1.0d, "CNIE_AMBIGU");
                    return DeterministicResult.decision(
                            new MatchDecision("AMBIGU", 0.0d, null, candidates, "MATCH_AMBIGU"));
                }
                if (selected != null && !samePatient(selected, cniePatient)) {
                    // INS and CNIE point to different patients; keep deterministic INS selection but this is a conflict signal.
                    // No explicit error code specified; treat as ambiguity to avoid unsafe selection.
                    List<MatchDecision.Candidate> candidates = new ArrayList<>();
                    candidates.add(candidateOf(selected, 1.0d, "INS_SELECTION"));
                    candidates.add(candidateOf(cniePatient, 1.0d, "CNIE_SELECTION"));
                    return DeterministicResult.decision(
                            new MatchDecision("AMBIGU", 0.0d, null, candidates, "MATCH_AMBIGU"));
                }
                if (selected == null) {
                    ResolvedMerge resolved = resolveMerged(cniePatient);
                    if (resolved.cycle) {
                        return DeterministicResult.decision(new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_CYCLE"));
                    }
                    selected = resolved.patient;
                    status = "MATCH_DETERMINISTE_CNIE";
                }
            }
        }

        if (c.establishmentCode() != null && c.ipp() != null) {
            Optional<LocalIdentifier> ipp = localIdentifierRepository.findByEstablishmentCodeAndIpp(c.establishmentCode(), c.ipp());
            if (ipp.isPresent()) {
                Patient ippPatient = ipp.get().getPatient();
                if (selected != null && !samePatient(selected, ippPatient)) {
                    return DeterministicResult.decision(new MatchDecision("AUCUN", 0.0d, null, List.of(), "IPP_CONFLIT"));
                }
                if (selected == null) {
                    ResolvedMerge resolved = resolveMerged(ippPatient);
                    if (resolved.cycle) {
                        return DeterministicResult.decision(new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_CYCLE"));
                    }
                    selected = resolved.patient;
                    status = "MATCH_DETERMINISTE_IPP";
                }
            }
        }

        return DeterministicResult.selected(selected, status);
    }

    private ResolvedMerge resolveMerged(Patient patient) {
        Patient current = patient;
        Set<String> seen = new HashSet<>();
        String startIns = norm(current.getIns());
        if (startIns != null) {
            seen.add(startIns);
        }
        for (int hops = 0; hops < MAX_MERGE_HOPS; hops++) {
            if (current.getStatut() != IdentityStatus.FUSIONNEE) {
                return new ResolvedMerge(current, false);
            }
            String mergedInto = norm(current.getMergedIntoIns());
            if (mergedInto == null) {
                return new ResolvedMerge(current, false);
            }
            if (!seen.add(mergedInto)) {
                return new ResolvedMerge(null, true);
            }
            Optional<Patient> next = patientRepository.findByIns(mergedInto);
            if (next.isEmpty()) {
                return new ResolvedMerge(null, true);
            }
            current = next.get();
        }
        if (current.getStatut() == IdentityStatus.FUSIONNEE) {
            return new ResolvedMerge(null, true);
        }
        return new ResolvedMerge(current, false);
    }

    private Patient disambiguateCnie(List<Patient> candidates, MatchCriteria c) {
        List<Patient> remaining = new ArrayList<>(candidates);
        if (remaining.size() == 1) {
            return remaining.get(0);
        }

        if (c.establishmentCode() != null && c.ipp() != null) {
            Optional<LocalIdentifier> ipp = localIdentifierRepository.findByEstablishmentCodeAndIpp(c.establishmentCode(), c.ipp());
            if (ipp.isPresent()) {
                Patient ippOwner = ipp.get().getPatient();
                List<Patient> byIpp = new ArrayList<>();
                for (Patient p : remaining) {
                    if (samePatient(p, ippOwner)) {
                        byIpp.add(p);
                    }
                }
                if (byIpp.size() == 1) {
                    return byIpp.get(0);
                }
                if (!byIpp.isEmpty()) {
                    remaining = byIpp;
                }
            }
        }

        int bestPriority = -1;
        List<Patient> byStatus = new ArrayList<>();
        for (Patient p : remaining) {
            int priority = statusPriority(p.getStatut());
            if (priority > bestPriority) {
                bestPriority = priority;
                byStatus.clear();
                byStatus.add(p);
            } else if (priority == bestPriority) {
                byStatus.add(p);
            }
        }
        if (byStatus.size() == 1) {
            return byStatus.get(0);
        }
        return null;
    }

    private int statusPriority(IdentityStatus status) {
        if (status == null) {
            return 0;
        }
        return switch (status) {
            case QUALIFIEE -> 4;
            case VALIDEE -> 3;
            case PROVISOIRE -> 2;
            case FUSIONNEE -> 1;
        };
    }

    private MatchDecision probabilistic(MatchCriteria c) {
        if (!hasEnoughCriteria(c)) {
            return new MatchDecision("AUCUN", 0.0d, null, List.of(), "VALIDATION_ERROR");
        }

        List<Patient> candidates = loadCandidates(c);
        if (candidates.isEmpty()) {
            return new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_INTROUVABLE");
        }

        LocalIdentifier ippOwner = findIppOwner(c);
        List<ScoredCandidate> scored = new ArrayList<>();
        for (Patient p : candidates) {
            double score = score(c, p, ippOwner);
            if (score > 0.0d) {
                scored.add(new ScoredCandidate(p, score));
            }
        }
        scored.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed().thenComparing(sc -> safeIns(sc.patient())));

        if (scored.isEmpty()) {
            return new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_INTROUVABLE");
        }

        ScoredCandidate top = scored.get(0);
        double topScore = top.score();
        ScoredCandidate second = scored.size() > 1 ? scored.get(1) : null;
        double secondScore = second == null ? -1.0d : second.score();

        if (topScore >= properties.possible()) {
            boolean secondIsPossible = secondScore >= properties.possible();
            boolean gapLargeEnough = !secondIsPossible || (topScore - secondScore) >= properties.ambiguityGap();

            if (topScore >= properties.certain() && gapLargeEnough) {
                return new MatchDecision("MATCH_PROBABLE_CERTAIN", topScore, top.patient(), List.of(), null);
            }
            if (secondIsPossible && (topScore - secondScore) < properties.ambiguityGap()) {
                List<MatchDecision.Candidate> ambiguous = new ArrayList<>();
                for (ScoredCandidate sc : scored) {
                    if (sc.score() >= properties.possible()) {
                        ambiguous.add(candidateOf(sc.patient(), sc.score(), "PROBABILISTE_AMBIGU"));
                    }
                }
                return new MatchDecision("AMBIGU", topScore, null, ambiguous, "MATCH_AMBIGU");
            }
            List<MatchDecision.Candidate> topCandidates = new ArrayList<>();
            for (int i = 0; i < scored.size() && i < 3; i++) {
                ScoredCandidate sc = scored.get(i);
                topCandidates.add(candidateOf(sc.patient(), sc.score(), "PROBABILISTE"));
            }
            return new MatchDecision("MATCH_POSSIBLE", topScore, top.patient(), topCandidates, null);
        }

        return new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_INTROUVABLE");
    }

    private boolean hasEnoughCriteria(MatchCriteria c) {
        boolean hasIdentifier = c.ins() != null || c.cnie() != null || c.ipp() != null;
        boolean hasNameAndDob = c.nom() != null && c.dateNaissance() != null;
        return hasIdentifier || hasNameAndDob;
    }

    private List<Patient> loadCandidates(MatchCriteria c) {
        if (c.dateNaissance() == null) {
            return List.of();
        }
        LocalDate from = c.dateNaissance().minusYears(1);
        LocalDate to = c.dateNaissance().plusYears(1);
        List<Patient> prefiltered = patientRepository.findCandidates(
                c.sexe(), from, to, IdentityStatus.FUSIONNEE, PageRequest.of(0, properties.maxCandidates()));
        if (c.nom() == null) {
            return prefiltered;
        }
        String queryPhonetic = NameNormalizer.phoneticKey(c.nom());
        List<Patient> filtered = new ArrayList<>();
        for (Patient p : prefiltered) {
            double nameScore = Similarity.name(c.nom(), p.getNom());
            boolean phoneticMatch = !queryPhonetic.isEmpty() && queryPhonetic.equals(NameNormalizer.phoneticKey(p.getNom()));
            if (nameScore > 0.0d || phoneticMatch) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    private double score(MatchCriteria c, Patient p, LocalIdentifier ippOwner) {
        double weighted = 0.0d;
        double totalWeight = 0.0d;

        if (c.nom() != null) {
            weighted += W_NOM * Similarity.name(c.nom(), p.getNom());
            totalWeight += W_NOM;
        }
        if (c.prenom() != null) {
            weighted += W_PRENOM * Similarity.name(c.prenom(), p.getPrenom());
            totalWeight += W_PRENOM;
        }
        if (c.dateNaissance() != null) {
            weighted += W_DATE * dateSimilarity(c.dateNaissance(), p.getDateNaissance());
            totalWeight += W_DATE;
        }
        if (c.sexe() != null) {
            double sexSim = (p.getSexe() != null && c.sexe().equals(norm(p.getSexe()))) ? 1.0d : 0.0d;
            weighted += W_SEXE * sexSim;
            totalWeight += W_SEXE;
        }

        if (totalWeight <= 0.0d) {
            return 0.0d;
        }

        double score = weighted / totalWeight;

        if (c.sexe() != null && p.getSexe() != null && !c.sexe().equals(norm(p.getSexe()))) {
            score = Math.min(score, 0.50d);
        }
        if (c.cnie() != null && p.getCnie() != null && !c.cnie().equals(norm(p.getCnie()))) {
            score = Math.min(score, 0.50d);
        }
        if (ippOwner != null && !samePatient(p, ippOwner.getPatient())) {
            score = Math.min(score, 0.50d);
        }
        return score;
    }

    private double dateSimilarity(LocalDate query, LocalDate candidate) {
        if (candidate == null) {
            return 0.0d;
        }
        if (query.equals(candidate)) {
            return 1.0d;
        }
        long days = Math.abs(ChronoUnit.DAYS.between(query, candidate));
        if (days <= 1) {
            return 0.8d;
        }
        if (query.getYear() == candidate.getYear()) {
            return 0.5d;
        }
        return 0.0d;
    }

    private LocalIdentifier findIppOwner(MatchCriteria c) {
        if (c.establishmentCode() == null || c.ipp() == null) {
            return null;
        }
        return localIdentifierRepository.findByEstablishmentCodeAndIpp(c.establishmentCode(), c.ipp()).orElse(null);
    }

    private MatchDecision attachIppIfNeeded(Patient selected, String deterministicStatus, MatchCriteria c) {
        if (!isDeterministic(deterministicStatus)) {
            return null;
        }
        if (c.establishmentCode() == null || c.ipp() == null) {
            return null;
        }
        try {
            Patient locked = patientRepository.findByIdForUpdate(selected.getId()).orElse(selected);
            Optional<LocalIdentifier> existing = localIdentifierRepository.findByEstablishmentCodeAndIpp(c.establishmentCode(), c.ipp());
            if (existing.isPresent()) {
                if (samePatient(locked, existing.get().getPatient())) {
                    return null;
                }
                return new MatchDecision("AUCUN", 0.0d, null, List.of(), "IPP_CONFLIT");
            }
            LocalIdentifier li = new LocalIdentifier();
            li.setEstablishmentCode(c.establishmentCode());
            li.setIpp(c.ipp());
            li.setPatient(locked);
            localIdentifierRepository.save(li);
            return null;
        } catch (DataIntegrityViolationException ex) {
            return new MatchDecision("AUCUN", 0.0d, null, List.of(), "IPP_CONFLIT");
        }
    }

    private boolean isDeterministic(String status) {
        return "MATCH_DETERMINISTE_INS".equals(status)
                || "MATCH_DETERMINISTE_CNIE".equals(status)
                || "MATCH_DETERMINISTE_IPP".equals(status);
    }

    private Patient reload(Patient patient) {
        if (patient == null || patient.getId() == null) {
            return patient;
        }
        return patientRepository.findById(patient.getId()).orElse(patient);
    }

    private boolean samePatient(Patient a, Patient b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.getId() != null && b.getId() != null) {
            return Objects.equals(a.getId(), b.getId());
        }
        String insA = norm(a.getIns());
        String insB = norm(b.getIns());
        return insA != null && insA.equals(insB);
    }

    private String safeIns(Patient patient) {
        return patient == null || patient.getIns() == null ? "" : patient.getIns();
    }

    private MatchDecision.Candidate candidateOf(Patient patient, double score, String raison) {
        String ins = patient == null ? null : patient.getIns();
        return new MatchDecision.Candidate(ins, score, raison);
    }

    private List<MatchDecision.Candidate> toCandidates(List<Patient> patients, double score, String raison) {
        List<MatchDecision.Candidate> result = new ArrayList<>();
        for (Patient p : patients) {
            result.add(candidateOf(p, score, raison));
        }
        return result;
    }

    private record ScoredCandidate(Patient patient, double score) {
    }

    private record ResolvedMerge(Patient patient, boolean cycle) {
    }

    private record DeterministicResult(Patient patient, String status, MatchDecision decision) {
        static DeterministicResult selected(Patient patient, String status) {
            return new DeterministicResult(patient, status, null);
        }

        static DeterministicResult decision(MatchDecision decision) {
            return new DeterministicResult(null, null, decision);
        }
    }
}
