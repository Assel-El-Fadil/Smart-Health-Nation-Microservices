package com.g1.msfacturationamo.stats;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
public class StatsController {

    private final AmoStatsService stats;

    public StatsController(AmoStatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/api/v1/amo/stats")
    public StatsResponse stats() {
        return stats.generate(Instant.now());
    }
}
