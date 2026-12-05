package com.g5.scribe.repository;
import com.g5.scribe.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface ScribeJobRepository extends JpaRepository<ScribeJob,String> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select j from ScribeJob j where j.id=:id") Optional<ScribeJob> findLocked(@Param("id") String id);
 @Query("select j from ScribeJob j where j.doctorInpe=:doctor and (:status is null or j.status=:status) and (lower(j.patientIns) like lower(concat('%',:q,'%')) or lower(j.encounterId) like lower(concat('%',:q,'%'))) ")
 Page<ScribeJob> search(@Param("doctor") String doctor,@Param("status") ScribeJobStatus status,@Param("q") String q,Pageable pageable);
 long countByDoctorInpeAndStatus(String doctorInpe,ScribeJobStatus status);
 @Query("select j from ScribeJob j where j.createdAt<:before and (j.transcription is not null or j.id in (select d.jobId from ScribeDraft d))")
 List<ScribeJob> expiredCandidates(@Param("before") java.time.Instant before,Pageable pageable);
}