package com.g4.mscertificationdmia.persistence;

import com.g4.mscertificationdmia.domain.CertificationDossier;
import com.g4.mscertificationdmia.domain.DossierStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import java.util.Collection;
import java.util.UUID;

public interface DossierRepository
        extends JpaRepository<CertificationDossier, UUID>, JpaSpecificationExecutor<CertificationDossier> {

    boolean existsByAiIdAndStatusNotIn(String aiId, Collection<DossierStatus> statuses);

    Page<CertificationDossier> findByOwnerUid(String ownerUid, Pageable pageable);

    /** SELECT ... FOR UPDATE: serializes upload, delete, submit and withdraw on the same dossier. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from CertificationDossier d where d.id = :id")
    Optional<CertificationDossier> findByIdForUpdate(@Param("id") UUID id);
}
