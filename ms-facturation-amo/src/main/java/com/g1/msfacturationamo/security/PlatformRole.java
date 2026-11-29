package com.g1.msfacturationamo.security;

/**
 * Consolidated 11 IAM roles defined in Coordination PV n°2 (25/11/2026).
 * Mirrors the identity service role contract; this service keeps its own copy.
 */
public enum PlatformRole {
    PATIENT,
    MEDECIN,
    RECEPTIONNISTE,
    PHARMACIEN,
    CHERCHEUR,
    COMITE_RECHERCHE,
    MEMBRE_COMITE_CERT,
    AGENT_AGENCE,
    DECLARANT_HOPITAL,
    ANALYSTE_CERT,
    AGENT_AMO
}
