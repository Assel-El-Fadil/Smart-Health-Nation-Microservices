package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.DgsnCitizen;
import org.springframework.data.jpa.repository.JpaRepository;

/** The simulated DGSN register, by CNIE (primary key). */
public interface DgsnCitizenRepository extends JpaRepository<DgsnCitizen, String> {
}
