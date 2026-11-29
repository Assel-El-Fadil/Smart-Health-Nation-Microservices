package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.AnalysteCert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Role data keyed by {@code users.id}; finders load the account in the same query. */
public interface AnalysteCertRepository extends JpaRepository<AnalysteCert, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<AnalysteCert> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Page<AnalysteCert> findAllBy(Pageable pageable);

    boolean existsByMatriculeCert(String matriculeCert);

    boolean existsByMatriculeCertAndUserIdNot(String matriculeCert, Long userId);
}
