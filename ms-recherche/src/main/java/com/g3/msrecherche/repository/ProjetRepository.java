package com.g3.msrecherche.repository;

import com.g3.msrecherche.entity.Projet;
import com.g3.msrecherche.entity.StatutProjet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProjetRepository extends JpaRepository<Projet, Long> {

    List<Projet> findByChercheurIdOrderByDateSoumissionDesc(String chercheurId);

    List<Projet> findByStatutInOrderByDateSoumissionAsc(Collection<StatutProjet> statuts);
}
