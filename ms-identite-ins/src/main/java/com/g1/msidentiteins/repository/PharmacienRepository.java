package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.Pharmacien;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Role data keyed by {@code users.id}; finders load the account in the same query. */
public interface PharmacienRepository extends JpaRepository<Pharmacien, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Pharmacien> findWithUserByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Page<Pharmacien> findAllBy(Pageable pageable);
}
