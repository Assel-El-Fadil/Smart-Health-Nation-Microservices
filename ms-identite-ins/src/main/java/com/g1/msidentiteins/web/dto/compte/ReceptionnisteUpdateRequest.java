package com.g1.msidentiteins.web.dto.compte;

import jakarta.validation.Valid;

/** Partial update of the account. Affectations have their own endpoints. */
public record ReceptionnisteUpdateRequest(
        @Valid CompteUpdateRequest compte) {
}
