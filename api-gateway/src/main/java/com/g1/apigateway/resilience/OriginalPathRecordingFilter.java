package com.g1.apigateway.resilience;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Records the path the client originally requested, before any filter (e.g. the circuit-breaker
 * {@code forward:} to the fallback) changes the request. Used as {@code instance} in the fallback
 * problem response. Only runs for routed requests.
 */
@Component
public class OriginalPathRecordingFilter implements GlobalFilter, Ordered {

    public static final String ORIGINAL_PATH_ATTR = OriginalPathRecordingFilter.class.getName() + ".originalPath";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getAttributes().putIfAbsent(ORIGINAL_PATH_ATTR, exchange.getRequest().getPath().value());
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
