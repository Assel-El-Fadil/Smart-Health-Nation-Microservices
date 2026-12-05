package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Creates the login account of a patient who already has an MPI identity. Name and CIN are not
 * sent: they are taken from the identity ({@code nom}, {@code prenom}, {@code cnie}), so the account
 * always matches the identity. The one-time passwords are sent to {@code email}.
 * <p>
 * If the person already has an account (same CIN, e.g. a doctor), the PATIENT role is added to it
 * and {@code email} must then be that account's e-mail.
 */
public record ComptePatientCreateRequest(
        @NotBlank @Size(max = 64) String ins,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {
}
