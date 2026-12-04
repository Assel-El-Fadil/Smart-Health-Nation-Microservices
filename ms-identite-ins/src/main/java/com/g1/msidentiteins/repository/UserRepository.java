package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Accounts ({@code users} with their {@code user_roles}): login lookups by e-mail (SUPER_ADMIN) or CIN
 * (one-time password), uniqueness checks, and accounts by role.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** CIN is stored upper case; callers pass a normalised value. */
    Optional<User> findByCin(String cin);

    boolean existsByCin(String cin);

    /** Accounts holding this role (among possibly others). */
    @Query(value = "select u from User u where :role member of u.roles",
            countQuery = "select count(u) from User u where :role member of u.roles")
    Page<User> findAllByRole(@Param("role") Role role, Pageable pageable);

    @Query("select count(u) from User u where :role member of u.roles and u.statutCompte = :statut")
    long countByRoleAndStatutCompte(@Param("role") Role role, @Param("statut") StatutCompte statut);
}
