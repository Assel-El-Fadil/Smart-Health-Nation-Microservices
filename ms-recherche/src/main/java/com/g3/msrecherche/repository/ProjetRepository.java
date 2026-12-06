package com.g3.msrecherche.repository;

import com.g3.msrecherche.entity.Projet;
import com.g3.msrecherche.entity.StatutProjet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProjetRepository extends JpaRepository<Projet, Long> {

    List<Projet> findByChercheurIdOrderByDateSoumissionDesc(String chercheurId);

    List<Projet> findByStatutInOrderByDateSoumissionAsc(Collection<StatutProjet> statuts);

    /**
     * Lit le projet en le verrouillant jusqu'à la fin de la transaction (SELECT ... FOR UPDATE).
     * Utilisé par le comité (Personne 2) : deux décisions simultanées sur le même projet
     * sont traitées l'une après l'autre, la seconde voit le statut déjà décidé.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Projet p where p.id = :id")
    Optional<Projet> findByIdForUpdate(@Param("id") Long id);
}
