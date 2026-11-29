package com.g1.msidentiteins.match;

import com.g1.msidentiteins.entity.Patient;

import java.util.List;

public record MatchDecision(String status, double score, Patient patient,
                            List<Candidate> candidats, String errorCode) {
    public record Candidate(String ins, double score, String raison) {}
}
