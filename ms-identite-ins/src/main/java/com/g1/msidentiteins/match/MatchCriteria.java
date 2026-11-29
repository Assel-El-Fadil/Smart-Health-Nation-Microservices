package com.g1.msidentiteins.match;

import java.time.LocalDate;

public record MatchCriteria(String ins, String cnie, String nom, String prenom,
                            LocalDate dateNaissance, String sexe,
                            String establishmentCode, String ipp) {}
