package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record IppRef(
        @JsonProperty("establishment_code") String establishmentCode,
        String ipp) {
}
