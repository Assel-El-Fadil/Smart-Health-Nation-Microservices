package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Hospital IPPs: by patient, or by {@code etablissement + IPP} (unique). */
public interface LocalIdentifierRepository extends JpaRepository<LocalIdentifier, Long> {

    List<LocalIdentifier> findByPatient(Patient patient);

    Optional<LocalIdentifier> findByEstablishmentCodeAndIpp(String establishmentCode, String ipp);
}
