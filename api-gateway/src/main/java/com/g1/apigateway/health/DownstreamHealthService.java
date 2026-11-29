package com.g1.apigateway.health;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.apigateway.config.DownstreamHealthProperties;
import io.netty.channel.ChannelOption;
import io.netty.resolver.DefaultAddressResolverGroup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.reactive.ReactiveLoadBalancer;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Probes configured downstream microservices in parallel over {@code GET /health}, normalises
 * their statuses ({@code "UP"} / {@code "ok"} -> {@code UP}, anything else -> {@code DOWN}),
 * caches the aggregated snapshot for {@code platform.health.cache-ttl}, and never leaks URLs,
 * hostnames, or exception messages in the returned {@link Health} details.
 */
@Service
public class DownstreamHealthService {

    public static final Status DEGRADED = new Status("DEGRADED");

    private static final Logger log = LoggerFactory.getLogger(DownstreamHealthService.class);
    private static final Set<String> EUREKA_REGISTERED_SERVICES = Set.of(
            "ms-identite-ins",
            "ms-facturation-amo"
    );

    private final DownstreamHealthProperties properties;
    private final WebClient webClient;
    private final ObjectProvider<ReactiveLoadBalancer.Factory<ServiceInstance>> loadBalancerFactoryProvider;
    private final ObjectMapper objectMapper;
    private final AtomicReference<CachedHealth> cache = new AtomicReference<>();

    public DownstreamHealthService(
            DownstreamHealthProperties properties,
            ObjectProvider<ReactiveLoadBalancer.Factory<ServiceInstance>> loadBalancerFactoryProvider,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.loadBalancerFactoryProvider = loadBalancerFactoryProvider;
        this.objectMapper = objectMapper;

        int timeoutMs = (int) Math.max(100L, properties.timeout().toMillis());
        HttpClient httpClient = HttpClient.create()
                .resolver(DefaultAddressResolverGroup.INSTANCE)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, timeoutMs)
                .responseTimeout(properties.timeout());

        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    void clearCache() {
        cache.set(null);
    }

    public Mono<Health> checkHealth() {
        CachedHealth cached = cache.get();
        Instant now = Instant.now();
        Duration ttl = properties.cacheTtl();
        if (cached != null && ttl != null && !ttl.isZero() && !ttl.isNegative()
                && cached.expiresAt().isAfter(now)) {
            return Mono.just(cached.health());
        }

        Map<String, String> configured = properties.services();
        if (configured.isEmpty()) {
            return Mono.just(Health.up().build());
        }

        return Flux.fromIterable(configured.entrySet())
                .flatMap(entry -> probeService(entry.getKey(), resolveBaseUri(entry.getKey(), entry.getValue())),
                        configured.size())
                .collectMap(ServiceProbeResult::service, ServiceProbeResult::summary)
                .map(results -> buildAggregatedHealth(configured.keySet(), results))
                .doOnNext(health -> {
                    if (ttl != null && !ttl.isZero() && !ttl.isNegative()) {
                        cache.set(new CachedHealth(health, Instant.now().plus(ttl)));
                    }
                });
    }

    private String resolveBaseUri(String serviceName, String configuredUri) {
        if (properties.useDiscovery()
                && EUREKA_REGISTERED_SERVICES.contains(serviceName)
                && configuredUri != null
                && !configuredUri.startsWith("lb://")) {
            return "lb://" + serviceName;
        }
        return configuredUri;
    }

    private Mono<ServiceProbeResult> probeService(String serviceName, String baseUri) {
        if (!StringUtils.hasText(baseUri)) {
            return Mono.just(new ServiceProbeResult(serviceName, new ServiceHealthSummary("DOWN", 0L)));
        }

        URI parsed;
        try {
            parsed = URI.create(baseUri.trim());
        } catch (IllegalArgumentException ex) {
            return Mono.just(new ServiceProbeResult(serviceName, new ServiceHealthSummary("DOWN", 0L)));
        }

        long startNanos = System.nanoTime();
        if ("lb".equalsIgnoreCase(parsed.getScheme())) {
            String serviceId = parsed.getHost();
            ReactiveLoadBalancer.Factory<ServiceInstance> factory = loadBalancerFactoryProvider.getIfAvailable();
            ReactiveLoadBalancer<ServiceInstance> balancer =
                    (StringUtils.hasText(serviceId) && factory != null) ? factory.getInstance(serviceId) : null;
            if (balancer == null) {
                return Mono.just(new ServiceProbeResult(
                        serviceName, new ServiceHealthSummary("DOWN", elapsedMillis(startNanos))));
            }
            return Mono.from(balancer.choose())
                    .flatMap(response -> {
                        if (response == null || !response.hasServer()) {
                            return Mono.just(new ServiceProbeResult(
                                    serviceName, new ServiceHealthSummary("DOWN", elapsedMillis(startNanos))));
                        }
                        return executeHttpProbe(serviceName, response.getServer().getUri().toString(), startNanos);
                    })
                    .timeout(properties.timeout())
                    .onErrorResume(ex -> failureResult(serviceName, startNanos, ex));
        }

        return executeHttpProbe(serviceName, baseUri, startNanos);
    }

    private Mono<ServiceProbeResult> executeHttpProbe(String serviceName, String baseUri, long startNanos) {
        String normalizedBase = baseUri.endsWith("/") ? baseUri.substring(0, baseUri.length() - 1) : baseUri;
        String targetUri = normalizedBase + "/health";

        return webClient.get()
                .uri(targetUri)
                .exchangeToMono(response -> {
                    if (!response.statusCode().is2xxSuccessful()) {
                        return response.releaseBody().thenReturn("DOWN");
                    }
                    return response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(this::extractNormalizedStatus);
                })
                .timeout(properties.timeout())
                .map(status -> new ServiceProbeResult(
                        serviceName,
                        new ServiceHealthSummary(status, elapsedMillis(startNanos))))
                .onErrorResume(ex -> failureResult(serviceName, startNanos, ex));
    }

    private Mono<ServiceProbeResult> failureResult(String serviceName, long startNanos, Throwable ex) {
        long latencyMs = elapsedMillis(startNanos);
        log.warn("Downstream health check failed for service='{}' reason={} latencyMs={}",
                serviceName, ex.getClass().getSimpleName(), latencyMs);
        return Mono.just(new ServiceProbeResult(
                serviceName,
                new ServiceHealthSummary("DOWN", latencyMs)));
    }

    String extractNormalizedStatus(String body) {
        if (!StringUtils.hasText(body)) {
            return "DOWN";
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            String rawStatus = root.path("status").asText("");
            if ("UP".equalsIgnoreCase(rawStatus) || "OK".equalsIgnoreCase(rawStatus)) {
                return "UP";
            }
            return "DOWN";
        } catch (Exception ignored) {
            return "DOWN";
        }
    }

    private static Health buildAggregatedHealth(Set<String> orderedNames, Map<String, ServiceHealthSummary> results) {
        Map<String, ServiceHealthSummary> orderedDetails = new LinkedHashMap<>();
        boolean anyDown = false;
        for (String name : orderedNames) {
            ServiceHealthSummary summary = results.getOrDefault(name, new ServiceHealthSummary("DOWN", 0L));
            orderedDetails.put(name, summary);
            if (!"UP".equals(summary.status())) {
                anyDown = true;
            }
        }
        Health.Builder builder = anyDown ? Health.status(DEGRADED) : Health.up();
        orderedDetails.forEach(builder::withDetail);
        return builder.build();
    }

    private static long elapsedMillis(long startNanos) {
        return Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
    }

    public record ServiceHealthSummary(String status, long latencyMs) {
    }

    private record ServiceProbeResult(String service, ServiceHealthSummary summary) {
    }

    private record CachedHealth(Health health, Instant expiresAt) {
    }
}
