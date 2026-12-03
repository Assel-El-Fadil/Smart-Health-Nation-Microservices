package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.MembreComiteCertification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Role data keyed by {@code users.id}; finders load the account in the same query. */
public interface MembreComiteCertificationRepository extends JpaRepository<MembreComiteCertification, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<MembreComiteCertification> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Page<MembreComiteCertification> findAllBy(Pageable pageable);

    boolean existsByMatriculeAgence(String matriculeAgence);

    boolean existsByMatriculeAgenceAndUserIdNot(String matriculeAgence, Long userId);
}
