package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.DeclarantHopital;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Role data keyed by {@code users.id}; finders load the account in the same query. */
public interface DeclarantHopitalRepository extends JpaRepository<DeclarantHopital, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<DeclarantHopital> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Page<DeclarantHopital> findAllBy(Pageable pageable);

    boolean existsByMatriculeProfessionnel(String matriculeProfessionnel);

    boolean existsByMatriculeProfessionnelAndUserIdNot(String matriculeProfessionnel, Long userId);
}
