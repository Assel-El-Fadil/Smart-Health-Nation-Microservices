package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.Medecin;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Role data keyed by {@code users.id}; finders load the account in the same query. */
public interface MedecinRepository extends JpaRepository<Medecin, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Medecin> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Page<Medecin> findAllBy(Pageable pageable);

    boolean existsByNumeroOrdre(String numeroOrdre);

    boolean existsByNumeroOrdreAndUserIdNot(String numeroOrdre, Long userId);
}
