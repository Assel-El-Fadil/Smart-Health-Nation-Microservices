package com.g4.macertsoc.persistance.depot;

import com.g4.macertsoc.persistance.entite.Recommandation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface RecommandationDepot
        extends JpaRepository<Recommandation, Long>, JpaSpecificationExecutor<Recommandation> {

    Optional<Recommandation> findByIdentifiant(String identifiant);

    List<Recommandation> findByIncidentIdOrderByCreeLeAsc(Long incidentId);
}

