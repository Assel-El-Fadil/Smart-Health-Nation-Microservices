package com.g1.msidentiteins.web.dto.compte;

/**
 * A PATIENT account and the INS it logs in as: the current INS of the linked MPI identity (if that
 * identity was merged into another one, the surviving INS), i.e. the value of the token's {@code ins} claim.
 */
public record ComptePatientResponse(
        CompteResponse compte,
        String ins) {
}
