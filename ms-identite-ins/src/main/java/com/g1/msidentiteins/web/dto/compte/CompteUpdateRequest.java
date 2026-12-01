package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update of the common account fields (shared by all the account's roles): null fields are left unchanged. */
public record CompteUpdateRequest(
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String nom,
        @Size(max = 80) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String prenom,
        @Pattern(regexp = CompteFormats.CIN_REGEX, message = CompteFormats.CIN_MESSAGE) String cin,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {
}
