package com.g4.macertsoc.integration.http;

import com.fasterxml.jackson.databind.JsonNode;
import com.g4.macertsoc.config.MacertProperties;
import com.g4.macertsoc.config.OptionsMetier;
import com.g4.macertsoc.erreur.ApiException;
import com.g4.macertsoc.erreur.CodeErreur;
import com.g4.macertsoc.integration.ClientComptesG1;
import com.g4.macertsoc.integration.ClientJetonSysteme;
import com.g4.macertsoc.integration.ClientsHttp;
import com.g4.macertsoc.integration.JetonSystemeIndisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Client REST des comptes G1 (D23) : scope {@code comptes.lecture}, délai de 3 s, une nouvelle tentative.
 * Accepte la forme minimale {@code {uid, statut, roles}} et la forme G1 {@code {compte: {id, nom, prenom,
 * roles, statut_compte}}}.
 */
@Component
@ConditionalOnProperty(name = "macert.stubs-enabled", havingValue = "false", matchIfMissing = true)
public class ClientHttpComptesG1 implements ClientComptesG1 {

    static final String SCOPE = "comptes.lecture";
    private static final Logger log = LoggerFactory.getLogger(ClientHttpComptesG1.class);

    private final RestClient restClient;
    private final MacertProperties proprietes;
    private final ClientJetonSysteme jetons;
    private final Clock horloge;
    private final Duration dureeCache;

    private volatile List<CompteG1> analystesEnCache;
    private volatile Instant cacheExpireLe = Instant.MIN;

    @Autowired
    public ClientHttpComptesG1(RestClient.Builder builder, MacertProperties proprietes, ClientJetonSysteme jetons,
                               Clock horloge, OptionsMetier options) {
        this(ClientsHttp.construire(builder, Duration.ofSeconds(3), Duration.ofSeconds(3)), proprietes, jetons,
                horloge, options.cacheComptes());
    }

    ClientHttpComptesG1(RestClient restClient, MacertProperties proprietes, ClientJetonSysteme jetons,
                        Clock horloge, Duration dureeCache) {
        this.restClient = restClient;
        this.proprietes = proprietes;
        this.jetons = jetons;
        this.horloge = horloge;
        this.dureeCache = dureeCache;
    }

    @Override
    public Optional<CompteG1> lireCompte(String uid) {
        if (uid == null || uid.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode corps = avecUneNouvelleTentative(() -> restClient.get()
                    .uri(base() + "/api/v1/ins/comptes/{uid}", uid.trim())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jetons.obtenirJeton(SCOPE))
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(JsonNode.class));
            return Optional.ofNullable(lire(corps));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Override
    public List<CompteG1> listerAnalystes() {
        Instant maintenant = horloge.instant();
        List<CompteG1> cache = analystesEnCache;
        if (cache != null && maintenant.isBefore(cacheExpireLe)) {
            return cache;
        }
        JsonNode page = avecUneNouvelleTentative(() -> restClient.get()
                .uri(base() + "/api/v1/ins/comptes/analystes-cert?statut=ACTIF&size=100")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jetons.obtenirJeton(SCOPE))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(JsonNode.class));
        List<CompteG1> analystes = new ArrayList<>();
        JsonNode contenu = page == null ? null : (page.has("content") ? page.get("content") : page);
        if (contenu != null && contenu.isArray()) {
            for (JsonNode element : contenu) {
                CompteG1 compte = lire(element);
                if (compte != null && compte.estActif()) {
                    analystes.add(compte);
                }
            }
        }
        analystesEnCache = List.copyOf(analystes);
        cacheExpireLe = maintenant.plus(dureeCache);
        return analystesEnCache;
    }

    /** Lit la forme minimale (D23) ou la forme G1 (objet {@code compte} imbriqué). */
    static CompteG1 lire(JsonNode noeud) {
        if (noeud == null || noeud.isNull()) {
            return null;
        }
        JsonNode c = noeud.has("compte") ? noeud.get("compte") : noeud;
        String uid = texte(c, "uid");
        if (uid == null) {
            uid = texte(c, "id");
        }
        if (uid == null) {
            return null;
        }
        String statut = texte(c, "statut");
        if (statut == null) {
            statut = texte(c, "statut_compte");
        }
        Set<String> roles = new LinkedHashSet<>();
        JsonNode r = c.get("roles");
        if (r != null && r.isArray()) {
            r.forEach(x -> roles.add(x.asText()));
        } else if (r != null && r.isTextual()) {
            roles.add(r.asText());
        }
        String prenom = texte(c, "prenom");
        String nom = texte(c, "nom");
        String nomAffiche = (prenom == null && nom == null) ? null
                : ((prenom == null ? "" : prenom + " ") + (nom == null ? "" : nom)).trim();
        return new CompteG1(uid, statut == null ? "ACTIF" : statut, Set.copyOf(roles), nomAffiche);
    }

    private static String texte(JsonNode n, String champ) {
        JsonNode v = n.get(champ);
        return v == null || v.isNull() ? null : v.asText();
    }

    private <T> T avecUneNouvelleTentative(Supplier<T> appel) {
        RuntimeException derniere = null;
        for (int essai = 0; essai < 2; essai++) {
            try {
                return appel.get();
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                    throw e;
                }
                if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                    jetons.invaliderCache();
                }
                derniere = e;
            } catch (JetonSystemeIndisponibleException | RestClientException e) {
                derniere = e;
            }
        }
        log.warn("G1 n'a pas répondu à la lecture d'un compte : {}", derniere.getClass().getSimpleName());
        throw new ApiException(CodeErreur.IDENTITE_INDISPONIBLE,
                "Le service d'identité (G1) ne répond pas : impossible de vérifier le compte. Réessayez plus tard.");
    }

    private String base() {
        return proprietes.services().identityBaseUrl().replaceAll("/+$", "");
    }
}
