package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.ConsentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

/** Consents by INS (primary key). */
public interface ConsentRecordRepository extends JpaRepository<ConsentRecord, String> {
}
