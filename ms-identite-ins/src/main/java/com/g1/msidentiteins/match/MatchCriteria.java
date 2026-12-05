package com.g1.msidentiteins.match;

import java.time.LocalDate;

/**
 * What a caller knows about a patient when asking {@code POST /api/v1/ins/match} (LOT 2): any of the INS,
 * CNIE or a hospital IPP (deterministic keys), and/or the demographics used for probabilistic scoring.
 */
public record MatchCriteria(String ins, String cnie, String nom, String prenom,
                            LocalDate dateNaissance, String sexe,
                            String establishmentCode, String ipp) {}
