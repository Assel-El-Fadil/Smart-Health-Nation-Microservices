package com.g3.msrecherche.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Propriétés "recherche.*" de application.yml. */
@ConfigurationProperties(prefix = "recherche")
public record RechercheProperties(EntrepotOmop entrepotOmop, Confidentialite confidentialite, Cors cors) {

    public record EntrepotOmop(String baseUrl) {
    }

    public record Confidentialite(int seuilMasquage) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
