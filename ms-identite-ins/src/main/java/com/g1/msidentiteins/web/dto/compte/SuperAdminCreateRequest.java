package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A SUPER_ADMIN account: logs in with e-mail + password (never with CIN + OTP); CIN optional. */
public record SuperAdminCreateRequest(
        @NotBlank @Size(max = 80) String nom,
        @NotBlank @Size(max = 80) String prenom,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 128) String password,
        @Pattern(regexp = CompteFormats.CIN_REGEX, message = CompteFormats.CIN_MESSAGE) String cin,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {

    @Override
    public String toString() {   // never log the password
        return "SuperAdminCreateRequest[nom=" + nom + ", prenom=" + prenom + ", email=" + email + "]";
    }
}
