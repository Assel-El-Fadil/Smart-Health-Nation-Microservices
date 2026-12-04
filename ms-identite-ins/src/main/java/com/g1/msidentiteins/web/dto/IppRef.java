package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A hospital patient number: the établissement code and its IPP. */
public record IppRef(
        @JsonProperty("establishment_code") String establishmentCode,
        String ipp) {
}
