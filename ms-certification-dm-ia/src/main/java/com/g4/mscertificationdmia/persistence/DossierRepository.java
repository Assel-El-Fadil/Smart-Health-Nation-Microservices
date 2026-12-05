package com.g4.mscertificationdmia.persistence;

import com.g4.mscertificationdmia.domain.CertificationDossier;
import com.g4.mscertificationdmia.domain.DossierStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.UUID;

public interface DossierRepository extends JpaRepository<CertificationDossier, UUID> {

    boolean existsByAiIdAndStatusNotIn(String aiId, Collection<DossierStatus> statuses);
}
