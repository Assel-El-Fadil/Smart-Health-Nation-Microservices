package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

public record ConsentUpdateRequest(
        @NotNull @JsonProperty("care_allowed") Boolean careAllowed,
        @NotNull @JsonProperty("ai_training_allowed") Boolean aiTrainingAllowed) {
}
