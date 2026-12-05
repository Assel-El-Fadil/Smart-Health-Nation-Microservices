package com.g1.msfacturationamo.repository;

import com.g1.msfacturationamo.entity.FsePharmacy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FsePharmacyRepository extends JpaRepository<FsePharmacy, Long> {

    /** Idempotency lookup keyed by the emitting system (unique constraint from Flyway V1). */
    Optional<FsePharmacy> findBySourceSystemAndIdempotencyKey(String sourceSystem, String idempotencyKey);

    Optional<FsePharmacy> findByFseId(String fseId);

    boolean existsByFseId(String fseId);
}
