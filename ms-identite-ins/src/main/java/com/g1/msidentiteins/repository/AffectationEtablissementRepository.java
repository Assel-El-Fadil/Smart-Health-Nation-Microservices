package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Affectations belong to one role of an account; every role-scoped query takes that role. */
public interface AffectationEtablissementRepository extends JpaRepository<AffectationEtablissement, Long> {

    List<AffectationEtablissement> findAllByUserIdAndRole(Long userId, Role role);

    /** All roles: the établissements an account may work for (token claims). */
    List<AffectationEtablissement> findAllByUserIdAndStatut(Long userId, StatutAffectation statut);

    /** Affectations of a whole page of accounts for one role in one query (avoids N+1). */
    List<AffectationEtablissement> findAllByRoleAndUserIdIn(Role role, Collection<Long> userIds);

    Optional<AffectationEtablissement> findByIdAndUserIdAndRole(Long id, Long userId, Role role);

    boolean existsByUserIdAndRoleAndEtablissementId(Long userId, Role role, String etablissementId);

    long countByUserIdAndRoleAndStatut(Long userId, Role role, StatutAffectation statut);

    void deleteAllByUserIdAndRole(Long userId, Role role);
}
