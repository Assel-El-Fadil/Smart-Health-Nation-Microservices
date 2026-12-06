package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.ComptePatient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** PATIENT role data keyed by {@code users.id}; finders load the account and the MPI identity in the same query. */
public interface ComptePatientRepository extends JpaRepository<ComptePatient, Long> {

    @EntityGraph(attributePaths = {"user", "patient"})
    Optional<ComptePatient> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "patient"})
    Page<ComptePatient> findAllBy(Pageable pageable);

    /** The link of an account, with its MPI identity (token claim). */
    @EntityGraph(attributePaths = "patient")
    Optional<ComptePatient> findWithPatientByUserId(Long userId);

    boolean existsByPatientId(Long patientId);
}
