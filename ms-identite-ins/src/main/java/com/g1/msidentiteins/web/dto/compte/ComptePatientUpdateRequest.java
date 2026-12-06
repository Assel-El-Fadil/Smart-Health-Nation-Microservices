package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

/**
 * Partial update of a patient's account: contact details only (null = unchanged). Name and CIN
 * come from the MPI identity and the linked identity cannot be changed.
 */
public record ComptePatientUpdateRequest(
        @Email @Size(max = 254) String email,
        @Pattern(regexp = CompteFormats.TELEPHONE_REGEX, message = CompteFormats.TELEPHONE_MESSAGE) String telephone) {
}
