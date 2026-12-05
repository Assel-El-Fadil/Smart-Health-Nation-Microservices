package com.g1.msidentiteins.entity;

/**
 * Trust level of an identity in the MPI ({@link Patient#getStatut()}), following the INS model.
 * Matching prefers stronger identities: QUALIFIEE, then VALIDEE, then PROVISOIRE.
 */
public enum IdentityStatus {
    /** Created without a verified identity document (e.g. emergency admission). */
    PROVISOIRE,
    /** Checked against an identity document by an operator. */
    VALIDEE,
    /** Validated and confirmed against the national register (CNIE verified with the DGSN). */
    QUALIFIEE,
    /** Duplicate merged into another identity ({@link Patient#getMergedIntoIns()}); kept for history. */
    FUSIONNEE
}
