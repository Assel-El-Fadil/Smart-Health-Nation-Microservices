package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Contract of the fse.validee event; emitted only by a real outbox adapter (Member 4). */
public record FseValidatedEvent(
        @JsonProperty("fse_id") String fseId,
        String ins,
        @JsonProperty("dispensation_id") String dispensationId,
        @JsonProperty("correlation_id") String correlationId
) {
}
