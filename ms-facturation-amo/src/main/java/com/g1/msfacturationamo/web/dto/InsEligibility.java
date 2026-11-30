package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Flat, minimal identity card returned by ms-identite-ins; no CNIE, name or IPP. */
public record InsEligibility(
        String ins,
        String statut,
        @JsonProperty("droits_ouverts") boolean droitsOuverts,
        @JsonProperty("organisme_amo") String organismeAmo,
        @JsonProperty("statut_ald") boolean statutAld
) {
}
