package com.g1.msidentiteins.service.compte;

/**
 * Seeded INPE (identifiant national du professionnel de santé) of MEDECIN and PHARMACIEN accounts.
 * School project: generated, never verified. Derived from the account id ({@code INPE} + 9 digits),
 * so a person holding both roles has one INPE and two accounts never share one. Same rule as the V7
 * backfill.
 */
public final class Inpe {

    private Inpe() {
    }

    public static String of(Long userId) {
        return "INPE" + String.format("%09d", userId);
    }
}
