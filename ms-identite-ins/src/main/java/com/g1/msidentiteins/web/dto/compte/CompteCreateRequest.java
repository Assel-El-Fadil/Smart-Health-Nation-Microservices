package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Account fields common to every role, sent when creating an account. The role is never part of
 * the request: each endpoint creates accounts of one fixed role.
 */
public record CompteCreateRequest(
        @NotBlank @Size(max = 80) String nom,
        @NotBlank @Size(max = 80) String prenom,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 128) String password,
        @Size(max = 32) String telephone) {

    @Override
    public String toString() {   // never log the password
        return "CompteCreateRequest[nom=" + nom + ", prenom=" + prenom + ", email=" + email + "]";
    }
}
