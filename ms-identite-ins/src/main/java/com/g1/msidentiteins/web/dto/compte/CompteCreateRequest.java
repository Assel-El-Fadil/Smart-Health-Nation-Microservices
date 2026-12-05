package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Account fields common to every role, sent when creating an account. The role is never part of
 * the request: each endpoint gives its own role. No password: these accounts log in with their
 * CIN and a one-time password sent to {@code email}.
 * <p>
 * If an account with this CIN already exists, the endpoint's role is ADDED to it (one person, one
 * account, several roles); the other fields of the existing account are kept, and {@code email}
 * must then match the existing one.
 */
public record CompteCreateRequest(
        @NotBlank @Size(max = 80) String nom,
        @NotBlank @Size(max = 80) String prenom,
        @NotBlank @Pattern(regexp = CompteFormats.CIN_REGEX, message = CompteFormats.CIN_MESSAGE) String cin,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {
}
