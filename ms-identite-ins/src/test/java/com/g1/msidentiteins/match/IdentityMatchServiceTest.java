package com.g1.msidentiteins.match;

import com.g1.msidentiteins.config.IdentityMatchProperties;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.LocalIdentifierRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdentityMatchServiceTest {

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private LocalIdentifierRepository localIdentifierRepository;

    private IdentityMatchService service;

    @BeforeEach
    void setUp() {
        IdentityMatchProperties properties = new IdentityMatchProperties(0.92d, 0.70d, 0.05d, 200);
        service = new IdentityMatchService(patientRepository, localIdentifierRepository, properties);
    }

    @Test
    void deterministicInsMatch() {
        Patient patient = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);
        when(patientRepository.findByIns("INS-1")).thenReturn(Optional.of(patient));
        when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));

        MatchDecision decision = service.match(new MatchCriteria("ins-1", null, null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_INS");
        assertThat(decision.score()).isEqualTo(1.0d);
        assertThat(decision.patient()).isSameAs(patient);
        assertThat(decision.errorCode()).isNull();
        assertThat(decision.candidats()).isEmpty();
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void mergedInsChainResolvesToTarget() {
        Patient merged = patient(1L, "INS-OLD", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.FUSIONNEE);
        merged.setMergedIntoIns("INS-MID");
        Patient mid = patient(2L, "INS-MID", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.FUSIONNEE);
        mid.setMergedIntoIns("INS-TARGET");
        Patient target = patient(3L, "INS-TARGET", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findByIns("INS-OLD")).thenReturn(Optional.of(merged));
        when(patientRepository.findByIns("INS-MID")).thenReturn(Optional.of(mid));
        when(patientRepository.findByIns("INS-TARGET")).thenReturn(Optional.of(target));
        when(patientRepository.findById(3L)).thenReturn(Optional.of(target));

        MatchDecision decision = service.match(new MatchCriteria("INS-OLD", null, null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_INS");
        assertThat(decision.patient()).isSameAs(target);
        assertThat(decision.errorCode()).isNull();
    }

    @Test
    void insCycleReturnsInsCycleError() {
        Patient a = patient(1L, "INS-A", "AA111", "A", "B", LocalDate.of(1990, 1, 1), "M", IdentityStatus.FUSIONNEE);
        a.setMergedIntoIns("INS-B");
        Patient b = patient(2L, "INS-B", "AA222", "C", "D", LocalDate.of(1991, 1, 1), "F", IdentityStatus.FUSIONNEE);
        b.setMergedIntoIns("INS-A");

        when(patientRepository.findByIns("INS-A")).thenReturn(Optional.of(a));
        when(patientRepository.findByIns("INS-B")).thenReturn(Optional.of(b));

        MatchDecision decision = service.match(new MatchCriteria("INS-A", null, null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("INS_CYCLE");
        assertThat(decision.patient()).isNull();
    }

    @Test
    void cnieLowercaseFallsBackToIgnoreCase() {
        Patient patient = patient(1L, "INS-1", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.VALIDEE);
        when(patientRepository.findAllByCnie("AB123456")).thenReturn(List.of());
        when(patientRepository.findAllByCnieIgnoreCase("AB123456")).thenReturn(List.of(patient));
        when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));

        MatchDecision decision = service.match(new MatchCriteria(null, "ab123456", null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_CNIE");
        assertThat(decision.patient()).isSameAs(patient);
        assertThat(decision.score()).isEqualTo(1.0d);
    }

    @Test
    void duplicateCnieDisambiguatedByIpp() {
        Patient p1 = patient(1L, "INS-1", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.PROVISOIRE);
        Patient p2 = patient(2L, "INS-2", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.PROVISOIRE);
        LocalIdentifier ipp = localIdentifier(10L, "HOSP-A", "IPP-1", p2);

        when(patientRepository.findAllByCnie("AB123456")).thenReturn(List.of(p1, p2));
        when(localIdentifierRepository.findByEstablishmentCodeAndIpp("HOSP-A", "IPP-1")).thenReturn(Optional.of(ipp));
        when(patientRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(p2));
        when(patientRepository.findById(2L)).thenReturn(Optional.of(p2));

        MatchDecision decision = service.match(new MatchCriteria(null, "AB123456", null, null, null, null, "HOSP-A", "IPP-1"));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_CNIE");
        assertThat(decision.patient()).isSameAs(p2);
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void duplicateCnieDisambiguatedByStatus() {
        Patient provisoire = patient(1L, "INS-1", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.PROVISOIRE);
        Patient qualifiee = patient(2L, "INS-2", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findAllByCnie("AB123456")).thenReturn(List.of(provisoire, qualifiee));
        when(patientRepository.findById(2L)).thenReturn(Optional.of(qualifiee));

        MatchDecision decision = service.match(new MatchCriteria(null, "AB123456", null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_CNIE");
        assertThat(decision.patient()).isSameAs(qualifiee);
    }

    @Test
    void duplicateCnieStillTiedReturnsAmbigu() {
        Patient p1 = patient(1L, "INS-1", "AB123456", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.VALIDEE);
        Patient p2 = patient(2L, "INS-2", "AB123456", "SARA", "NADA", LocalDate.of(1992, 2, 2), "F", IdentityStatus.VALIDEE);

        when(patientRepository.findAllByCnie("AB123456")).thenReturn(List.of(p1, p2));

        MatchDecision decision = service.match(new MatchCriteria(null, "AB123456", null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("AMBIGU");
        assertThat(decision.errorCode()).isEqualTo("MATCH_AMBIGU");
        assertThat(decision.patient()).isNull();
        assertThat(decision.candidats()).hasSize(2);
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void ippExactMatch() {
        Patient patient = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);
        LocalIdentifier ipp = localIdentifier(10L, "HOSP-A", "IPP-1", patient);

        when(localIdentifierRepository.findByEstablishmentCodeAndIpp("HOSP-A", "IPP-1")).thenReturn(Optional.of(ipp));
        when(patientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(patient));
        when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));

        MatchDecision decision = service.match(new MatchCriteria(null, null, null, null, null, null, "hosp-a", "ipp-1"));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_IPP");
        assertThat(decision.patient()).isSameAs(patient);
        assertThat(decision.score()).isEqualTo(1.0d);
    }

    @Test
    void ippConflictAfterCnieSelection() {
        Patient cniePatient = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);
        Patient other = patient(2L, "INS-2", "BB222", "OTHER", "PERSON", LocalDate.of(1980, 1, 1), "F", IdentityStatus.QUALIFIEE);
        LocalIdentifier ipp = localIdentifier(10L, "HOSP-A", "IPP-1", other);

        when(patientRepository.findAllByCnie("AA111")).thenReturn(List.of(cniePatient));
        when(localIdentifierRepository.findByEstablishmentCodeAndIpp("HOSP-A", "IPP-1")).thenReturn(Optional.of(ipp));

        MatchDecision decision = service.match(new MatchCriteria(null, "AA111", null, null, null, null, "HOSP-A", "IPP-1"));

        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("IPP_CONFLIT");
        assertThat(decision.patient()).isNull();
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void probabilisticAlamiAlAmiDobPlusMinusOneDayReturnsPossible() {
        Patient candidate = patient(1L, "INS-1", "AA111", "AL AMI", "KARIM",
                LocalDate.of(1990, 1, 2), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findCandidates(eq(null), eq(LocalDate.of(1989, 1, 1)), eq(LocalDate.of(1991, 1, 1)),
                eq(IdentityStatus.FUSIONNEE), any(Pageable.class))).thenReturn(List.of(candidate));

        MatchDecision decision = service.match(new MatchCriteria(null, null, "ALAMI", null, LocalDate.of(1990, 1, 1), null, null, null));

        assertThat(decision.status()).isEqualTo("MATCH_POSSIBLE");
        assertThat(decision.errorCode()).isNull();
        assertThat(decision.patient()).isSameAs(candidate);
        assertThat(decision.candidats()).isNotEmpty();
        // nom: Similarity.name("ALAMI","AL AMI")=0.85 weight 0.35, date: ±1 day=0.8 weight 0.30
        double expected = (0.35d * 0.85d + 0.30d * 0.8d) / (0.35d + 0.30d);
        assertThat(decision.score()).isCloseTo(expected, within(0.000001d));
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void probabilisticVetoSexeAndCnieCapsScore() {
        Patient candidate = patient(1L, "INS-1", "BB222", "ALAMI", "KARIM",
                LocalDate.of(1990, 1, 1), "F", IdentityStatus.QUALIFIEE);

        when(patientRepository.findCandidates(eq("M"), eq(LocalDate.of(1989, 1, 1)), eq(LocalDate.of(1991, 1, 1)),
                eq(IdentityStatus.FUSIONNEE), any(Pageable.class))).thenReturn(List.of(candidate));

        MatchDecision decision = service.match(new MatchCriteria(null, "AA111", "ALAMI", "KARIM",
                LocalDate.of(1990, 1, 1), "M", null, null));

        assertThat(decision.score()).isLessThanOrEqualTo(0.50d);
        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("INS_INTROUVABLE");
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void ambiguityBetweenTwoCloseCandidates() {
        Patient p1 = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);
        Patient p2 = patient(2L, "INS-2", "AA112", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findCandidates(eq("M"), eq(LocalDate.of(1989, 1, 1)), eq(LocalDate.of(1991, 1, 1)),
                eq(IdentityStatus.FUSIONNEE), any(Pageable.class))).thenReturn(List.of(p1, p2));

        MatchDecision decision = service.match(new MatchCriteria(null, null, "ALAMI", "KARIM",
                LocalDate.of(1990, 1, 1), "M", null, null));

        assertThat(decision.status()).isEqualTo("AMBIGU");
        assertThat(decision.errorCode()).isEqualTo("MATCH_AMBIGU");
        assertThat(decision.patient()).isNull();
        assertThat(decision.candidats()).hasSizeGreaterThanOrEqualTo(2);
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void noCriteriaReturnsValidationError() {
        MatchDecision decision = service.match(new MatchCriteria(null, null, null, null, null, null, null, null));

        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("VALIDATION_ERROR");
        assertThat(decision.patient()).isNull();
    }

    @Test
    void noCandidateReturnsInsIntrouvable() {
        when(patientRepository.findCandidates(eq(null), eq(LocalDate.of(1989, 1, 1)), eq(LocalDate.of(1991, 1, 1)),
                eq(IdentityStatus.FUSIONNEE), any(Pageable.class))).thenReturn(List.of());

        MatchDecision decision = service.match(new MatchCriteria(null, null, "ALAMI", null, LocalDate.of(1990, 1, 1), null, null, null));

        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("INS_INTROUVABLE");
    }

    @Test
    void ippSavedForDeterministicMatch() {
        Patient patient = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findByIns("INS-1")).thenReturn(Optional.of(patient));
        when(patientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(patient));
        when(localIdentifierRepository.findByEstablishmentCodeAndIpp("HOSP-A", "IPP-9")).thenReturn(Optional.empty());
        when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));

        MatchDecision decision = service.match(new MatchCriteria("INS-1", null, null, null, null, null, "HOSP-A", "IPP-9"));

        assertThat(decision.status()).isEqualTo("MATCH_DETERMINISTE_INS");
        ArgumentCaptor<LocalIdentifier> captor = ArgumentCaptor.forClass(LocalIdentifier.class);
        verify(localIdentifierRepository).save(captor.capture());
        LocalIdentifier saved = captor.getValue();
        assertThat(saved.getEstablishmentCode()).isEqualTo("HOSP-A");
        assertThat(saved.getIpp()).isEqualTo("IPP-9");
        assertThat(saved.getPatient()).isSameAs(patient);
    }

    @Test
    void ippNotSavedForProbabilisticMatch() {
        Patient candidate = patient(1L, "INS-1", "AA111", "AL AMI", "KARIM",
                LocalDate.of(1990, 1, 2), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findCandidates(eq(null), eq(LocalDate.of(1989, 1, 1)), eq(LocalDate.of(1991, 1, 1)),
                eq(IdentityStatus.FUSIONNEE), any(Pageable.class))).thenReturn(List.of(candidate));

        MatchDecision decision = service.match(new MatchCriteria(null, null, "ALAMI", null,
                LocalDate.of(1990, 1, 1), null, "HOSP-A", "IPP-9"));

        assertThat(decision.status()).isEqualTo("MATCH_POSSIBLE");
        verify(localIdentifierRepository, never()).save(any());
    }

    @Test
    void dataIntegrityViolationOnIppSaveReturnsIppConflict() {
        Patient patient = patient(1L, "INS-1", "AA111", "ALAMI", "KARIM", LocalDate.of(1990, 1, 1), "M", IdentityStatus.QUALIFIEE);

        when(patientRepository.findByIns("INS-1")).thenReturn(Optional.of(patient));
        when(patientRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(patient));
        when(localIdentifierRepository.findByEstablishmentCodeAndIpp("HOSP-A", "IPP-9")).thenReturn(Optional.empty());
        when(localIdentifierRepository.save(any(LocalIdentifier.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        MatchDecision decision = service.match(new MatchCriteria("INS-1", null, null, null, null, null, "HOSP-A", "IPP-9"));

        assertThat(decision.status()).isEqualTo("AUCUN");
        assertThat(decision.errorCode()).isEqualTo("IPP_CONFLIT");
        assertThat(decision.patient()).isNull();
    }

    private static Patient patient(Long id, String ins, String cnie, String nom, String prenom,
                                   LocalDate dateNaissance, String sexe, IdentityStatus statut) {
        Patient p = new Patient();
        setField(p, "id", id);
        p.setIns(ins);
        p.setCnie(cnie);
        p.setNom(nom);
        p.setPrenom(prenom);
        p.setDateNaissance(dateNaissance);
        p.setSexe(sexe);
        p.setStatut(statut);
        return p;
    }

    private static LocalIdentifier localIdentifier(Long id, String establishmentCode, String ipp, Patient patient) {
        LocalIdentifier li = new LocalIdentifier();
        setField(li, "id", id);
        li.setEstablishmentCode(establishmentCode);
        li.setIpp(ipp);
        li.setPatient(patient);
        return li;
    }

    private static void setField(Object target, String name, Object value) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
