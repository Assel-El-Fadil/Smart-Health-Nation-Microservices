package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.IdentityMergeLog;
import com.g1.msidentiteins.entity.MergeAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Merge / split audit trail: the latest operation between two INS (idempotence and split), and the
 * history of an INS ({@code GET /api/v1/ins/merge/history}).
 */
public interface IdentityMergeLogRepository extends JpaRepository<IdentityMergeLog, Long> {

    Optional<IdentityMergeLog> findFirstBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
            String sourceIns, String targetIns, MergeAction action);

    List<IdentityMergeLog> findBySourceInsAndTargetInsAndActionOrderByCreatedAtDesc(
            String sourceIns, String targetIns, MergeAction action);

    List<IdentityMergeLog> findBySourceInsOrTargetInsOrderByCreatedAtDesc(
            String sourceIns, String targetIns);
}
