package com.g1.msfacturationamo.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * PostgreSQL for integration tests: a Testcontainers PostgreSQL when Docker is available,
 * otherwise an existing database given by {@code IT_DB_URL}, {@code IT_DB_USERNAME} and
 * {@code IT_DB_PASSWORD}. Tests using it are disabled (reported as skipped) when neither is
 * available.
 */
public final class TestPostgres {

    public static final String DISABLED_REASON =
            "Needs Docker (Testcontainers) or an external PostgreSQL via IT_DB_URL/IT_DB_USERNAME/IT_DB_PASSWORD";

    private static final String EXTERNAL_DB_URL = System.getenv("IT_DB_URL");
    private static PostgreSQLContainer<?> container;

    private TestPostgres() {
    }

    /** For {@code @EnabledIf("com.g1.msfacturationamo.support.TestPostgres#available")}. */
    public static boolean available() {
        return EXTERNAL_DB_URL != null || dockerAvailable();
    }

    public static void register(DynamicPropertyRegistry registry) {
        if (EXTERNAL_DB_URL != null) {
            registry.add("spring.datasource.url", () -> EXTERNAL_DB_URL);
            registry.add("spring.datasource.username", () -> System.getenv("IT_DB_USERNAME"));
            registry.add("spring.datasource.password", () -> System.getenv("IT_DB_PASSWORD"));
            return;
        }
        PostgreSQLContainer<?> postgres = start();
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @SuppressWarnings("resource") // lives for the whole test JVM; stopped by the Testcontainers reaper
    private static synchronized PostgreSQLContainer<?> start() {
        if (container == null) {
            container = new PostgreSQLContainer<>("postgres:16").withDatabaseName("facturation_amo");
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
