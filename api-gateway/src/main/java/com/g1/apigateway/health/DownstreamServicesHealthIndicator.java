package com.g1.apigateway.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.ReactiveHealthIndicator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Exposes downstream service health under Actuator component {@code downstreamServices}
 * and health group {@code /actuator/health/services}.
 */
@Component("downstreamServices")
public class DownstreamServicesHealthIndicator implements ReactiveHealthIndicator {

    private final DownstreamHealthService downstreamHealthService;

    public DownstreamServicesHealthIndicator(DownstreamHealthService downstreamHealthService) {
        this.downstreamHealthService = downstreamHealthService;
    }

    @Override
    public Mono<Health> health() {
        return downstreamHealthService.checkHealth();
    }
}
