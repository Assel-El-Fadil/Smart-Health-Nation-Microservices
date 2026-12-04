package com.g1.msidentiteins.match;

import com.g1.msidentiteins.entity.Patient;

import java.util.List;

/**
 * Outcome of {@link IdentityMatchService#match}: a {@code status} (e.g. {@code MATCH_DETERMINISTE_INS},
 * {@code MATCH_PROBABLE_CERTAIN}, {@code MATCH_POSSIBLE}, {@code AUCUN}, {@code AMBIGU}), the score, the selected
 * patient if any, the scored candidates when several are close, and an error code when the request is refused.
 */
public record MatchDecision(String status, double score, Patient patient,
                            List<Candidate> candidats, String errorCode) {
    /** A scored candidate identity and why it was proposed. */
    public record Candidate(String ins, double score, String raison) {}
}
