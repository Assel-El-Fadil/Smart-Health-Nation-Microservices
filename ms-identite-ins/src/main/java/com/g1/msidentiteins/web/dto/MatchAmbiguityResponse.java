package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 422 answer of {@code POST /api/v1/ins/match} when several identities are too close to choose: the
 * candidates and their scores, for a human to decide.
 */
public record MatchAmbiguityResponse(
        String code,
        String message,
        @JsonProperty("match_candidats") List<MatchCandidateDto> candidats) {
}
