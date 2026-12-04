package com.g4.macertsoc.securite;

import java.util.List;

/**
 * Annuaire des référents enregistrés dans S3 (D8, §12.2) : un compte G1 est référent si son {@code uid}
 * y figure, quel que soit son rôle.
 * <p>
 * Implémentation par défaut : {@link SecuriteConfig#annuaireReferentsVide()} (aucun référent). La tâche T28
 * (administration des référents) fournit l'implémentation adossée à la table des référents : il suffit de
 * déclarer un {@code @Component} qui implémente cette interface pour remplacer la version vide.
 */
public interface AnnuaireReferents {

    /** Services dont ce compte est référent (titulaire ou suppléant) ; liste vide s'il ne l'est pas. */
    List<ServiceReferent> servicesDe(String uid);
}
