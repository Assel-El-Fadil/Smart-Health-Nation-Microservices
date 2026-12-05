package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.OtpChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** Pending one-time passwords, one per account (keyed by {@code user_id}). */
public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {

    /** Locks the row so concurrent verifications of one code cannot both count as the same attempt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OtpChallenge c where c.userId = :userId")
    Optional<OtpChallenge> findForUpdate(@Param("userId") Long userId);
}
