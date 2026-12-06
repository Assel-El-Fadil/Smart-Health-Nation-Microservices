package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.ConsentSource;

import java.time.Instant;

/** A patient's consent ({@code GET/PUT /api/v1/ins/{ins}/consent}). */
public record ConsentResponse(
        String ins,
        @JsonProperty("care_allowed") boolean careAllowed,
        @JsonProperty("ai_training_allowed") boolean aiTrainingAllowed,
        ConsentSource source,
        @JsonProperty("updated_by") String updatedBy,
        @JsonProperty("updated_at") Instant updatedAt) {
}
