package com.g1.apigateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Rate-limiting settings ({@code platform.rate-limit.*}). Per-route limits live on the routes.
 *
 * @param trustedProxies       number of trusted reverse proxies for X-Forwarded-For; 0 = ignore the header
 * @param failOpenWarnInterval minimum interval between "rate limiter failing open" warnings
 */
@ConfigurationProperties("platform.rate-limit")
public record RateLimitProperties(
        @DefaultValue("0") int trustedProxies,
        @DefaultValue("30s") Duration failOpenWarnInterval) {

    public RateLimitProperties {
        if (trustedProxies < 0) {
            throw new IllegalStateException("platform.rate-limit.trusted-proxies must be >= 0");
        }
    }
}
