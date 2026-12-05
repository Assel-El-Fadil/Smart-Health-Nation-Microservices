package com.g1.msidentiteins.web.compte;

/**
 * Paths of the account API. Everything sits under {@code /api/v1/ins}, the prefix the api-gateway
 * routes to ms-identite-ins (route {@code identity-api}, forwarded without rewriting, JWT required).
 * The extra {@code /comptes} segment keeps these paths apart from the LOT 3 {@code /api/v1/ins/{ins}}
 * patient endpoints.
 */
public final class ComptesApi {

    public static final String BASE = "/api/v1/ins/comptes";

    public static final String AGENTS_AGENCE = BASE + "/agents-agence";
    public static final String MEMBRES_COMITE_CERTIFICATION = BASE + "/membres-comite-certification";
    public static final String ANALYSTES_CERT = BASE + "/analystes-cert";
    public static final String MEDECINS = BASE + "/medecins";
    public static final String DECLARANTS_HOPITAL = BASE + "/declarants-hopital";
    public static final String RECEPTIONNISTES = BASE + "/receptionnistes";
    public static final String CHERCHEURS = BASE + "/chercheurs";
    public static final String MEMBRES_COMITE_RECHERCHE = BASE + "/membres-comite-recherche";
    public static final String PHARMACIENS = BASE + "/pharmaciens";
    public static final String AGENTS_AMO = BASE + "/agents-amo";
    public static final String ADMINS_PHARMACIE = BASE + "/admins-pharmacie";
    public static final String ANALYSTES_FRAUDE = BASE + "/analystes-fraude";
    public static final String PATIENTS = BASE + "/patients";
    public static final String SUPER_ADMINS = BASE + "/super-admins";

    private ComptesApi() {
    }
}
