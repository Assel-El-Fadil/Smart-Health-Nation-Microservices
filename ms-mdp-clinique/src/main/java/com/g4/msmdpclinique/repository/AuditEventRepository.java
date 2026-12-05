package com.g4.msmdpclinique.repository;

import com.g4.msmdpclinique.entity.AuditEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AuditEventRepository extends MongoRepository<AuditEvent, String> {

    long countByOutcome(String outcome);
}
