package com.g1.msidentiteins.web.dto;

/** One candidate identity of an ambiguous match: INS, score (0 to 1) and reason. */
public record MatchCandidateDto(String ins, double score, String raison) {
}
