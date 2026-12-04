package com.g1.msidentiteins.web.dto.compte;

/** A PHARMACIEN account and its seeded INPE (the professional profile is owned by G3). */
public record PharmacienResponse(
        CompteResponse compte,
        String inpe) {
}
