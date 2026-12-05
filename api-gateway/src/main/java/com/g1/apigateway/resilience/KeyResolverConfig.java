package com.g1.apigateway.resilience;

import com.g1.apigateway.config.RateLimitProperties;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.Principal;

/**
 * Rate-limit keys, referenced per route as {@code #{@ipKeyResolver}} / {@code #{@userKeyResolver}}.
 * Keys are never empty. Redis bucket names already include the route id, so routes sharing a
 * resolver still have separate buckets.
 */
@Configuration(proxyBeanMethods = false)
public class KeyResolverConfig {

    static final String UNKNOWN_CLIENT = "unknown";

    /**
     * Client IP. Uses the connection's remote address unless {@code RATE_LIMIT_TRUSTED_PROXIES > 0},
     * in which case the address added by the outermost trusted proxy is taken from
     * X-Forwarded-For. Primary: also the gateway's default resolver.
     */
    @Bean
    @Primary
    KeyResolver ipKeyResolver(RateLimitProperties properties) {
        RemoteAddressResolver addressResolver = remoteAddressResolver(properties.trustedProxies());
        return exchange -> Mono.just("ip:" + clientIp(addressResolver, exchange));
    }

    /**
     * Authenticated JWT subject ({@code sub}); falls back to the client IP when there is no
     * authenticated principal, so the key is never empty.
     */
    @Bean
    KeyResolver userKeyResolver(RateLimitProperties properties) {
        RemoteAddressResolver addressResolver = remoteAddressResolver(properties.trustedProxies());
        return exchange -> exchange.getPrincipal()
                .map(Principal::getName)
                .filter(StringUtils::hasText)
                .map(subject -> "user:" + subject)
                .switchIfEmpty(Mono.fromSupplier(() -> "ip:" + clientIp(addressResolver, exchange)));
    }

    static RemoteAddressResolver remoteAddressResolver(int trustedProxies) {
        return trustedProxies > 0
                ? XForwardedRemoteAddressResolver.maxTrustedIndex(trustedProxies)
                : new RemoteAddressResolver() {
                    // default method: exchange.getRequest().getRemoteAddress(), header ignored
                };
    }

    static String clientIp(RemoteAddressResolver resolver, ServerWebExchange exchange) {
        InetSocketAddress address = resolver.resolve(exchange);
        if (address == null) {
            return UNKNOWN_CLIENT;
        }
        String ip = address.getAddress() != null ? address.getAddress().getHostAddress() : address.getHostString();
        return StringUtils.hasText(ip) ? ip : UNKNOWN_CLIENT;
    }
}
