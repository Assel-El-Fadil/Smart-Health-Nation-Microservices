package com.g1.apigateway.resilience;

import com.g1.apigateway.config.RateLimitProperties;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ConfigurationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

/**
 * Rate limiter bean (replaces the auto-configured {@code redisRateLimiter}) and circuit-breaker
 * state-transition logging.
 */
@Configuration(proxyBeanMethods = false)
public class ResilienceConfig {

    private static final Logger breakerLog = LoggerFactory.getLogger("com.g1.apigateway.circuitbreaker");

    /** Same wiring as GatewayRedisAutoConfiguration#redisRateLimiter, plus fail-open visibility. */
    @Bean
    RedisRateLimiter redisRateLimiter(ReactiveStringRedisTemplate redisTemplate,
                                      @Qualifier(RedisRateLimiter.REDIS_SCRIPT_NAME) RedisScript<List<Long>> redisScript,
                                      ConfigurationService configurationService,
                                      RateLimitProperties properties) {
        return new FailOpenAwareRedisRateLimiter(redisTemplate, redisScript, configurationService,
                properties.failOpenWarnInterval());
    }

    /** Logs CLOSED / OPEN / HALF_OPEN transitions of every breaker (OPEN and FORCED_OPEN at WARN). */
    @Bean
    RegistryEventConsumer<CircuitBreaker> circuitBreakerTransitionLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                attach(event.getAddedEntry());
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
                attach(event.getNewEntry());
            }
        };
    }

    private static void attach(CircuitBreaker breaker) {
        breaker.getEventPublisher().onStateTransition(event -> {
            CircuitBreaker.StateTransition transition = event.getStateTransition();
            boolean opening = transition.getToState() == CircuitBreaker.State.OPEN
                    || transition.getToState() == CircuitBreaker.State.FORCED_OPEN;
            String message = "Circuit breaker '{}' changed state: {} -> {}";
            if (opening) {
                breakerLog.warn(message, event.getCircuitBreakerName(), transition.getFromState(), transition.getToState());
            } else {
                breakerLog.info(message, event.getCircuitBreakerName(), transition.getFromState(), transition.getToState());
            }
        });
    }
}
