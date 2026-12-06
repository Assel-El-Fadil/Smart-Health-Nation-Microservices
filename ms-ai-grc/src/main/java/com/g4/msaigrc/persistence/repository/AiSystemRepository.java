package com.g4.msaigrc.persistence.repository;

import com.g4.msaigrc.domain.AiSystemStatus;
import com.g4.msaigrc.persistence.entity.AiSystemEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AiSystemRepository extends JpaRepository<AiSystemEntity, UUID> {
    Page<AiSystemEntity> findAllByOwnerUidOrderByDeclaredAtDesc(String ownerUid, Pageable pageable);
    Page<AiSystemEntity> findAllByStatusOrderByDeclaredAtAsc(AiSystemStatus status, Pageable pageable);
    Page<AiSystemEntity> findAllByStatusIn(java.util.Collection<AiSystemStatus> statuses, Pageable pageable);
    Page<AiSystemEntity> findAllByStatusAndAssignedAgentUid(AiSystemStatus status, String assignedAgentUid, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ai from AiSystemEntity ai where ai.id = :id")
    Optional<AiSystemEntity> findByIdForUpdate(@Param("id") UUID id);
}
