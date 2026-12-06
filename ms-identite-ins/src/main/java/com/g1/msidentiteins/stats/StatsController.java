package com.g1.msidentiteins.stats;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
public class StatsController {

    private final IdentityStatsService stats;

    public StatsController(IdentityStatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/api/v1/identite/stats")
    public StatsResponse stats() {
        return stats.generate(Instant.now());
    }
}
