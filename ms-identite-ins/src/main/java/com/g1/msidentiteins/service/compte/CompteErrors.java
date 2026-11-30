package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.web.BadRequestException;
import com.g1.msidentiteins.web.BusinessRuleException;
import com.g1.msidentiteins.web.ConflictException;
import com.g1.msidentiteins.web.NotFoundException;

/**
 * Business errors of the account domain. The exception type fixes the HTTP status:
 * 400 invalid input, 404 not found, 409 conflict with existing data/state, 422 business rule.
 * Rendered in the uniform error format by the exception advice.
 */
final class CompteErrors {

    private CompteErrors() {
    }

    /** 404. Same answer whether the id does not exist or belongs to another role (no information leak). */
    static NotFoundException compteIntrouvable(Long id) {
        return new NotFoundException("COMPTE_INTROUVABLE", "Compte introuvable : " + id);
    }

    /** 404. */
    static NotFoundException affectationIntrouvable(Long id) {
        return new NotFoundException("AFFECTATION_INTROUVABLE", "Affectation introuvable : " + id);
    }

    /** 409. */
    static ConflictException emailDejaUtilise() {
        return new ConflictException("EMAIL_DEJA_UTILISE", "Cette adresse e-mail est déjà utilisée.");
    }

    /** 409 (matricule, numéro d'ordre...). */
    static ConflictException identifiantDejaUtilise(String champ) {
        return new ConflictException("IDENTIFIANT_DEJA_UTILISE",
                "La valeur de « " + champ + " » est déjà utilisée par un autre compte.");
    }

    /** 409. */
    static ConflictException affectationEnDouble(String etablissementId) {
        return new ConflictException("AFFECTATION_EN_DOUBLE",
                "Ce compte est déjà affecté à l'établissement " + etablissementId + ".");
    }

    /** 409: a receptionist already has an ACTIVE affectation. */
    static ConflictException affectationActiveExistante() {
        return new ConflictException("AFFECTATION_ACTIVE_EXISTANTE",
                "Un réceptionniste ne peut avoir qu'une seule affectation active.");
    }

    /** 400: inconsistent dates in the request. */
    static BadRequestException datesMandatInvalides() {
        return new BadRequestException("DATES_MANDAT_INVALIDES",
                "La date de fin de mandat ne peut pas précéder la date de début.");
    }

    /** 400: the service value is not valid for this role. */
    static BadRequestException serviceAffectationInvalide(String detail) {
        return new BadRequestException("SERVICE_AFFECTATION_INVALIDE", detail);
    }

    /** 422: this role may not have établissement affectations at all. */
    static BusinessRuleException affectationNonAutorisee(Object role) {
        return new BusinessRuleException("AFFECTATION_NON_AUTORISEE",
                "Les comptes " + role + " ne peuvent pas avoir d'affectation d'établissement.");
    }

    /** 422: deactivating this account would leave the platform without an active super admin. */
    static BusinessRuleException dernierSuperAdmin() {
        return new BusinessRuleException("DERNIER_SUPER_ADMIN",
                "Impossible de désactiver le dernier super administrateur actif.");
    }

    /** 422: the role is not handled by this service. */
    static BusinessRuleException roleNonSupporte(Object role) {
        return new BusinessRuleException("ROLE_NON_SUPPORTE",
                "Le rôle " + role + " n'est pas géré par ce service.");
    }
}
