package com.g4.msaigrc.web;

import java.time.Instant;
import java.util.List;

public record ErrorResponse(int status, String error, String code, String message, String path,
                            Instant timestamp, String correlation_id, List<Object> details) {
    public ErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }
}
