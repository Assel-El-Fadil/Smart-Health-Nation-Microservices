package com.g1.apigateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Downstream service health aggregation settings ({@code platform.health.*}).
 *
 * @param timeout        per-service probe timeout (connect + response)
 * @param cacheTtl       how long aggregated probe results are cached ({@code 0s} disables caching)
 * @param useDiscovery   when {@code true}, rewrites default localhost HTTP targets for Eureka services to {@code lb://}
 * @param services       ordered map of service name to base URL (e.g. {@code http://localhost:8001} or {@code lb://ms-identite-ins})
 */
@ConfigurationProperties("platform.health")
public record DownstreamHealthProperties(
        @DefaultValue("1500ms") Duration timeout,
        @DefaultValue("5s") Duration cacheTtl,
        @DefaultValue("false") boolean useDiscovery,
        Map<String, String> services
) {
    public DownstreamHealthProperties {
        services = services == null ? Map.of() : new LinkedHashMap<>(services);
    }
}
