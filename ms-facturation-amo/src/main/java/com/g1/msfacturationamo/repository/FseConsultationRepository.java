package com.g1.msfacturationamo.repository;

import com.g1.msfacturationamo.entity.FseConsultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FseConsultationRepository extends JpaRepository<FseConsultation, Long> {
    Optional<FseConsultation> findBySourceSystemAndIdempotencyKey(String sourceSystem, String idempotencyKey);

    Optional<FseConsultation> findByFseId(String fseId);
}
