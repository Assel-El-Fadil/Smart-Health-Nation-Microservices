package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

/** New consent values; both are required ({@code PUT /api/v1/ins/{ins}/consent}). */
public record ConsentUpdateRequest(
        @NotNull @JsonProperty("care_allowed") Boolean careAllowed,
        @NotNull @JsonProperty("ai_training_allowed") Boolean aiTrainingAllowed) {
}
