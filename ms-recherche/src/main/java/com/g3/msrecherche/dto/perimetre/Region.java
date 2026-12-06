package com.g3.msrecherche.dto.perimetre;

/**
 * Régions de l'entrepôt OMOP. Le code est la valeur de la colonne "region" des vues recherche_vues.
 */
public enum Region {
    FES("fes"),
    RABAT("rabat"),
    TANGER("tanger");

    private final String code;

    Region(String code) {
        this.code = code;
    }

    /** Valeur de la colonne "region" dans les vues recherche_vues. */
    public String code() {
        return code;
    }
}
