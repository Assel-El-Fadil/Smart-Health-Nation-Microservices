package com.g1.msidentiteins.entity;

/** Result of a CNIE check against the simulated DGSN register ({@link DgsnCitizen}). */
public enum DgsnVerificationStatus {
    /** The card exists and is valid: the identity can be qualified. */
    VALID,
    /** The card was declared stolen: refused. */
    STOLEN,
    /** Unknown card number. */
    NOT_FOUND
}
