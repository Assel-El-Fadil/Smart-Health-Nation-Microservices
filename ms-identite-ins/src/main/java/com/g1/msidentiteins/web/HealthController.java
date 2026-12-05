package com.g1.msidentiteins.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Plain {@code GET /health} answering {@code {"status":"UP","service":"ms-identite-ins"}}: the probe the
 * gateway's downstream health check calls. Public; the Spring probes stay under {@code /actuator/health}.
 */
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "ms-identite-ins");
    }
}
