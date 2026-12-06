package com.g1.msfacturationamo.stats;

import java.util.List;
import java.util.Map;

public record StatsResponse(String source, String genere_le, List<Element> elements) {

    public record Element(String code, String libelle, String affichage, Map<String, ?> donnees) {
    }

    public record Category(String categorie, long valeur) {
    }
}
