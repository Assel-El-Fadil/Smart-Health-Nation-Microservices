package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record MatchAmbiguityResponse(
        String code,
        String message,
        @JsonProperty("match_candidats") List<MatchCandidateDto> candidats) {
}
