package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Ends a committee member's mandate on the given date (not before its start). */
public record FinMandatRequest(
        @NotNull @JsonProperty("date_fin_mandat") LocalDate dateFinMandat) {
}
