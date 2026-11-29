package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    Optional<Patient> findByIns(String ins);

    Optional<Patient> findByCnieIgnoreCase(String cnie);

    boolean existsByIns(String ins);
}
