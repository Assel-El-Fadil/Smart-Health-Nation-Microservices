package com.g3.msrecherche.service;

import com.g3.msrecherche.config.RechercheProperties;
import org.springframework.stereotype.Component;

/** Masque un effectif lorsque sa valeur est sous le seuil de confidentialité configuré. */
@Component
public class ConfidentialityPolicy {

    private final int threshold;

    public ConfidentialityPolicy(RechercheProperties properties) {
        this.threshold = properties.confidentialite().seuilMasquage();
        if (threshold < 1) {
            throw new IllegalStateException("Le seuil de masquage doit être supérieur à zéro.");
        }
    }

    public Integer maskCount(Integer count) {
        if (count == null) {
            return null;
        }
        if (count < 0) {
            throw new IllegalArgumentException("Un effectif ne peut pas être négatif.");
        }
        return count < threshold ? null : count;
    }
}
