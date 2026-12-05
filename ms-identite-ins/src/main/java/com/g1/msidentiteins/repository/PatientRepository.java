package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * MPI identities: lookups by INS / CNIE, a locked re-read before attaching an IPP, and the candidate
 * prefilter of probabilistic matching (sex and birth-date window; names are compared in Java).
 */
public interface PatientRepository extends JpaRepository<Patient, Long> {

    Optional<Patient> findByIns(String ins);

    Optional<Patient> findByCnieIgnoreCase(String cnie);

    boolean existsByIns(String ins);

    /** Exact CNIE lookup, index-friendly via ix_patient_cnie (callers uppercase first). */
    Optional<Patient> findByCnie(String cnie);

    /** All patients sharing a CNIE, for disambiguation before any write. */
    List<Patient> findAllByCnie(String cnie);

    /** Case-insensitive variant kept for the legacy /by-cnie endpoint. */
    List<Patient> findAllByCnieIgnoreCase(String cnie);

    /** Re-read a patient under a pessimistic write lock before attaching an IPP. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patient p where p.id = :id")
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    Optional<Patient> findByIdForUpdate(@Param("id") Long id);

    /** Candidate prefilter: names are filtered in Java, not in SQL. */
    @Query("select p from Patient p "
            + "where (:sexe is null or p.sexe = :sexe) "
            + "and p.dateNaissance between :from and :to "
            + "and p.statut <> :excluded")
    List<Patient> findCandidates(@Param("sexe") String sexe,
                                 @Param("from") LocalDate dateFrom,
                                 @Param("to") LocalDate dateTo,
                                 @Param("excluded") IdentityStatus excluded,
                                 Pageable pageable);
}
