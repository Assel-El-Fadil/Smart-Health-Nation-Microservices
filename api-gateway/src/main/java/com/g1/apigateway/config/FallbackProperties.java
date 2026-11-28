package com.g1.apigateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Circuit-breaker fallback settings ({@code platform.fallback.*}).
 *
 * @param retryAfter value of the {@code Retry-After} header (sent in whole seconds)
 */
@ConfigurationProperties("platform.fallback")
public record FallbackProperties(@DefaultValue("10s") Duration retryAfter) {
}
