package com.g1.apigateway.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Redis for tests: a Testcontainers {@code redis:7-alpine} when Docker is available, otherwise an
 * existing Redis given by {@code TEST_REDIS_HOST} / {@code TEST_REDIS_PORT}. Tests that need Redis
 * are disabled (reported as skipped) when neither is available.
 */
public final class TestRedis {

    private static final String EXTERNAL_HOST = System.getenv("TEST_REDIS_HOST");
    private static final String EXTERNAL_PORT = System.getenv().getOrDefault("TEST_REDIS_PORT", "6379");
    private static final boolean DOCKER = EXTERNAL_HOST == null && dockerAvailable();
    private static GenericContainer<?> container;

    private TestRedis() {
    }

    /** For {@code @EnabledIf("com.g1.apigateway.support.TestRedis#available")}. */
    public static boolean available() {
        return EXTERNAL_HOST != null || DOCKER;
    }

    public static void register(DynamicPropertyRegistry registry) {
        if (EXTERNAL_HOST != null) {
            registry.add("spring.data.redis.host", () -> EXTERNAL_HOST);
            registry.add("spring.data.redis.port", () -> EXTERNAL_PORT);
        } else if (DOCKER) {
            GenericContainer<?> redis = start();
            registry.add("spring.data.redis.host", redis::getHost);
            registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        }
        // else: defaults (localhost:6379); if nothing listens there the limiter fails open.
    }

    @SuppressWarnings("resource") // lives for the whole test JVM; stopped by the Testcontainers reaper
    private static synchronized GenericContainer<?> start() {
        if (container == null) {
            container = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
            container.start();
        }
        return container;
    }

    private static boolean dockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable e) {
            return false;
        }
    }
}
