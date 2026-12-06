package com.g3.msrecherche.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

/**
 * Données de démonstration de l'espace Comité (Personne 2), pour tester sans attendre l'espace Chercheur.
 * <p>
 * Uniquement en profil {@code dev}, et seulement si la table {@code projet} est vide : relancer
 * l'application ne crée pas de doublons. Désactivable avec {@code SEED_DEMO=false}.
 * Mêmes projets que le mode démo du frontend (recherche-ui/src/api/comiteMock.ts).
 * <p>
 * Insertion en SQL (et non via JPA) pour pouvoir antidater les projets : l'entité Projet
 * impose la date du jour à la création.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(name = "recherche.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final JdbcTemplate jdbc;

    public DevDataSeeder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Integer nbProjets = jdbc.queryForObject("SELECT count(*) FROM recherche.projet", Integer.class);
        if (nbProjets != null && nbProjets > 0) {
            log.info("[DEV] Données de démo non insérées : {} projet(s) déjà présent(s).", nbProjets);
            return;
        }

        projet("Complications du diabète de type 2 chez l'adulte",
                "Étude rétrospective des complications micro- et macrovasculaires chez les patients diabétiques "
                        + "de type 2 suivis dans les CHU.",
                "Identifier les facteurs associés aux amputations et aux rétinopathies sévères.",
                "Patients de 40 à 75 ans · Rabat-Salé-Kénitra et Casablanca-Settat · 2020-2025",
                "chercheur-elmansouri", "SOUMIS", 6, 6);

        projet("Hypertension artérielle et insuffisance rénale chronique",
                "Analyse de la progression de l'insuffisance rénale chez les patients hypertendus.",
                "Mesurer l'effet du contrôle tensionnel sur le débit de filtration glomérulaire.",
                "Patients hypertendus suivis depuis plus de 2 ans · Toutes régions · 2018-2025",
                "chercheur-benali", "SOUMIS", 4, 4);

        projet("Asthme pédiatrique et pollution urbaine",
                "Corrélation entre les pics de pollution et les hospitalisations pour crise d'asthme.",
                "Quantifier le risque d'hospitalisation lors des pics de particules fines.",
                "Enfants de 2 à 15 ans · Casablanca-Settat · 2022-2025",
                "chercheur-tazi", "EN_EVALUATION", 10, 2);

        long accepte = projet("Dépistage du cancer du col de l'utérus",
                "Évaluation de la couverture du dépistage et du délai de prise en charge.",
                "Réduire le délai entre dépistage positif et première consultation spécialisée.",
                "Femmes de 30 à 65 ans · Fès-Meknès · 2021-2025",
                "chercheur-alaoui", "ACCEPTE", 20, 12);
        decision(accepte, "ACCEPTE", "Protocole clair, périmètre proportionné.", "membre-comite-1", 12);

        long refuse = projet("Données génétiques et maladies rares",
                "Constitution d'une cohorte nationale de patients atteints de maladies rares.",
                "Recenser les variants génétiques les plus fréquents.",
                "Tous patients · Toutes régions · Sans limite de période",
                "chercheur-idrissi", "REFUSE", 25, 18);
        decision(refuse, "REFUSE", "Périmètre trop large : préciser la population et la période étudiées.",
                "membre-comite-2", 18);

        log.info("[DEV] Données de démo insérées : 5 projets (2 soumis, 1 en évaluation, 1 accepté, 1 refusé).");
    }

    private long projet(String titre, String description, String objectif, String perimetre,
                        String chercheurId, String statut, int soumisIlYaJours, int majIlYaJours) {
        Long id = jdbc.queryForObject("""
                        INSERT INTO recherche.projet
                            (titre, description, objectif, perimetre, chercheur_id, statut, date_soumission, date_mise_a_jour)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        RETURNING id
                        """, Long.class,
                titre, description, objectif, perimetre, chercheurId, statut,
                ilYa(soumisIlYaJours), ilYa(majIlYaJours));
        if (id == null) {
            throw new IllegalStateException("Insertion du projet de démo impossible : " + titre);
        }
        return id;
    }

    private void decision(long projetId, String type, String commentaire, String membreId, int ilYaJours) {
        jdbc.update("""
                        INSERT INTO recherche.decision_comite
                            (projet_id, type_decision, commentaire, membre_comite_id, date_decision)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                projetId, type, commentaire, membreId, ilYa(ilYaJours));
    }

    private static Timestamp ilYa(int jours) {
        return Timestamp.from(Instant.now().minus(Duration.ofDays(jours)));
    }
}
