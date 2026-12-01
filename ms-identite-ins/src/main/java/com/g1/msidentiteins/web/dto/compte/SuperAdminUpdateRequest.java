package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update of a SUPER_ADMIN account (null = unchanged); a new password is hashed. */
public record SuperAdminUpdateRequest(
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String nom,
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String prenom,
        @Email @Size(max = 254) String email,
        @Size(min = 12, max = 128) String password,
        @Pattern(regexp = CompteFormats.CIN_REGEX, message = CompteFormats.CIN_MESSAGE) String cin,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {

    @Override
    public String toString() {   // never log the password
        return "SuperAdminUpdateRequest[nom=" + nom + ", prenom=" + prenom + ", email=" + email + "]";
    }

    /** The common fields, for the shared update logic. */
    public CompteUpdateRequest compte() {
        return new CompteUpdateRequest(nom, prenom, cin, email, telephone);
    }
}
