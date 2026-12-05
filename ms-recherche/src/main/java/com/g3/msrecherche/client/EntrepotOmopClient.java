package com.g3.msrecherche.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Accès aux données de ms-entrepot-omop (port 8006).
 * Contrat à valider avec le groupe Entrepôt OMOP.
 */
@Component
public class EntrepotOmopClient {

    private final RestClient entrepotOmopRestClient;

    public EntrepotOmopClient(RestClient entrepotOmopRestClient) {
        this.entrepotOmopRestClient = entrepotOmopRestClient;
    }

    // TODO : appels vers les vues / statistiques exposées par ms-entrepot-omop
}
