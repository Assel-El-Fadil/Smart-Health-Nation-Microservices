package com.g5.scribe.repository;
import com.g5.scribe.domain.ScribeDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ScribeDraftRepository extends JpaRepository<ScribeDraft,String> {
 Optional<ScribeDraft> findByJobId(String jobId);
}