package com.g1.msidentiteins.entity;

/**
 * Account status ({@code users.statut_compte}). Deleting an account sets it to INACTIF (soft delete).
 */
public enum StatutCompte {
    /** Can log in and receive tokens. */
    ACTIF,
    /** Deactivated: no login, no new tokens, refresh tokens refused. */
    INACTIF
}
