package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update of the common account fields: null fields are left unchanged. */
public record CompteUpdateRequest(
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String nom,
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String prenom,
        @Email @Size(max = 254) String email,
        @Size(min = 8, max = 128) String password,
        @Size(max = 32) String telephone) {

    @Override
    public String toString() {   // never log the password
        return "CompteUpdateRequest[nom=" + nom + ", prenom=" + prenom + ", email=" + email + "]";
    }
}
