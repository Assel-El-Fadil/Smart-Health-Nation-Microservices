package com.g1.msfacturationamo.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final int port;

    public HealthController(@Value("${server.port}") int port) {
        this.port = port;
    }

    /** Public liveness probe: no PII, no identity claims. */
    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "ms-facturation-amo", "port", port);
    }
}
