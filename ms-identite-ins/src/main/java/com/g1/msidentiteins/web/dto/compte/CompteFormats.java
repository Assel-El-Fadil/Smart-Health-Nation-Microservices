package com.g1.msidentiteins.web.dto.compte;

/** Formats of the account identifiers, shared by the request DTOs and the login form. */
public final class CompteFormats {

    /** Moroccan CIN / CNIE: one or two letters followed by digits (e.g. AB123456), case-insensitive. */
    public static final String CIN_REGEX = "^[A-Za-z]{1,2}[0-9]{3,8}$";
    public static final String CIN_MESSAGE = "CIN invalide (ex. AB123456)";

    /** Telephone in international form, digits only after an optional '+' (e.g. +212612345678); ready for SMS. */
    public static final String TELEPHONE_REGEX = "^\\+?[0-9]{8,15}$";
    public static final String TELEPHONE_MESSAGE = "numéro de téléphone invalide (ex. +212612345678)";

    private CompteFormats() {
    }
}
