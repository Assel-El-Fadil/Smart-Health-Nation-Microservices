package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.StatutAffectation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AffectationEtablissementRepository extends JpaRepository<AffectationEtablissement, Long> {

    List<AffectationEtablissement> findAllByUserId(Long userId);

    List<AffectationEtablissement> findAllByUserIdAndStatut(Long userId, StatutAffectation statut);

    /** Affectations of a whole page of accounts in one query (avoids N+1). */
    List<AffectationEtablissement> findAllByUserIdIn(Collection<Long> userIds);

    Optional<AffectationEtablissement> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndEtablissementId(Long userId, String etablissementId);

    long countByUserIdAndStatut(Long userId, StatutAffectation statut);
}
