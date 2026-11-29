package com.g1.apigateway.resilience;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ConfigurationService;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Standard {@link RedisRateLimiter} (token bucket, fail-open behaviour unchanged) that makes the
 * fail-open state visible: when Redis cannot be reached, the parent allows the request and
 * reports {@code X-RateLimit-Remaining: -1}; this class then logs a WARN, at most once per
 * configured interval, instead of letting the outage go unnoticed.
 */
public class FailOpenAwareRedisRateLimiter extends RedisRateLimiter {

    /**
     * Own logger name: the parent class logs through {@code LogFactory.getLog(getClass())}, i.e. under
     * THIS class's name, with an ERROR + stack trace per request while Redis is down. That logger is
     * turned off in application.yml; this one carries the throttled WARN.
     */
    static final String LOGGER_NAME = "com.g1.apigateway.ratelimit";
    private static final Logger log = LoggerFactory.getLogger(LOGGER_NAME);
    private static final String FAIL_OPEN_REMAINING = "-1";

    private final long warnIntervalNanos;
    private final AtomicLong lastWarnNanos = new AtomicLong(System.nanoTime() - Long.MAX_VALUE / 2);

    public FailOpenAwareRedisRateLimiter(ReactiveStringRedisTemplate redisTemplate, RedisScript<List<Long>> script,
                                         ConfigurationService configurationService, Duration warnInterval) {
        super(redisTemplate, script, configurationService);
        this.warnIntervalNanos = warnInterval.toNanos();
    }

    @Override
    public Mono<Response> isAllowed(String routeId, String id) {
        return super.isAllowed(routeId, id).doOnNext(response -> {
            if (response.isAllowed() && FAIL_OPEN_REMAINING.equals(response.getHeaders().get(getRemainingHeader()))) {
                warnThrottled(routeId);
            }
        });
    }

    private void warnThrottled(String routeId) {
        long now = System.nanoTime();
        long last = lastWarnNanos.get();
        if (now - last >= warnIntervalNanos && lastWarnNanos.compareAndSet(last, now)) {
            log.warn("Rate limiter FAILING OPEN (route '{}'): Redis is unreachable, requests are allowed "
                    + "without limits. Check Redis and /actuator/health. (Logged at most every {}s.)",
                    routeId, Duration.ofNanos(warnIntervalNanos).toSeconds());
        }
    }
}
