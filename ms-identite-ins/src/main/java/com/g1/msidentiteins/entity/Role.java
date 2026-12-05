package com.g1.msidentiteins.entity;

/**
 * The 11 IAM roles of Coordination PV n°2 (25/11/2026), the two roles added at the groups' request
 * ({@link #ADMIN_PHARMACIE}, {@link #ANALYSTE_FRAUDE}), and the platform administrator {@link #SUPER_ADMIN}.
 * Stored by name ({@code users.role}) and carried by name in the token's {@code roles} claim.
 * One account = one role.
 */
public enum Role {
    /** Citizen/patient, identified by the INS (LOT 3 MPI). Not stored in {@code users}. */
    PATIENT,
    /** G5. Role table {@code medecin} + établissement affectations. */
    MEDECIN,
    /** G5. No role table; at most one ACTIVE établissement affectation. */
    RECEPTIONNISTE,
    /** G3 owns the professional profile; role table {@code pharmacien} holds only the seeded INPE. */
    PHARMACIEN,
    /** Hub / ms-recherche owns the researcher profile; plain account here. */
    CHERCHEUR,
    /** Hub / ms-recherche ethics committee (the "COMITE" role; distinct from MEMBRE_COMITE_CERT). Plain account. */
    COMITE_RECHERCHE,
    /** G1 (S2) certification committee member (the "MEMBRE_COMITE_CERTIFICATION" role). Role table. */
    MEMBRE_COMITE_CERT,
    /** G1 (S1 + S2) agency agent. Role table {@code agent_agence}. */
    AGENT_AGENCE,
    /** G1 (S3) hospital declarant (RSSI / hospital IT). Role table + établissement affectations. */
    DECLARANT_HOPITAL,
    /** G1 (S3) CERT analyst. Role table {@code analyste_cert}. */
    ANALYSTE_CERT,
    /** AMO (health insurance) agent; used by LOT 3 identity merge/split rules. Plain account. */
    AGENT_AMO,
    /** Pharmacy administrator (pharmacy side of the platform, e.g. G2 ms-pharmacy-sentinel). Plain account. */
    ADMIN_PHARMACIE,
    /** AMO fraud analyst (G1 ms-ia-fraude: reviews flagged FSE and anomaly scores). Plain account. */
    ANALYSTE_FRAUDE,
    /**
     * Platform administrator: manages every account here (including other super admins) and is the
     * role downstream services accept for their management endpoints. Plain account, no établissement.
     * The first one is created at startup from {@code SUPER_ADMIN_EMAIL}/{@code SUPER_ADMIN_PASSWORD}.
     */
    SUPER_ADMIN
}
