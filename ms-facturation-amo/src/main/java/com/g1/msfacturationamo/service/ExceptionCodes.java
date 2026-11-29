package com.g1.msfacturationamo.service;

/** Stable error codes shared by the pharmacy flow and the global exception handler. */
public final class ExceptionCodes {

    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String MALFORMED_REQUEST = "MALFORMED_REQUEST";
    public static final String INS_INCONNU = "INS_INCONNU";
    public static final String CONFLIT_IDEMPOTENCE = "CONFLIT_IDEMPOTENCE";
    public static final String PRESCRIPTION_INVALIDE = "PRESCRIPTION_INVALIDE";
    public static final String DROITS_FERMES = "DROITS_FERMES";
    public static final String CONSENTEMENT_REFUSE = "CONSENTEMENT_REFUSE";
    public static final String FRAUDE_REJETEE = "FRAUDE_REJETEE";
    public static final String LIQUIDATION_INDISPONIBLE = "LIQUIDATION_INDISPONIBLE";
    public static final String INS_SERVICE_INDISPONIBLE = "INS_SERVICE_INDISPONIBLE";
    public static final String INS_SERVICE_TIMEOUT = "INS_SERVICE_TIMEOUT";
    public static final String UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String ERREUR_INTERNE = "ERREUR_INTERNE";

    private ExceptionCodes() {
        // utility class
    }
}
