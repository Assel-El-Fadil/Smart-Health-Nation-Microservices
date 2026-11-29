package com.g1.msidentiteins.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MySQLContainer;

/**
 * MySQL for integration tests: a Testcontainers MySQL when Docker is available, otherwise an
 * existing database given by {@code IT_DB_URL}, {@code IT_DB_USERNAME}, {@code IT_DB_PASSWORD}
 * (e.g. the local identity_it database). Tests using it are disabled (reported as skipped) when
 * neither is available.
 */
public final class TestDatabase {

    public static final String DISABLED_REASON =
            "Needs Docker (Testcontainers) or an external MySQL via IT_DB_URL/IT_DB_USERNAME/IT_DB_PASSWORD";

    private static final String MYSQL_TIME_PARAMS =
            "preserveInstants=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true";
    private static final String EXTERNAL_DB_URL = System.getenv("IT_DB_URL");
    private static MySQLContainer<?> container;

    private TestDatabase() {
    }

    /** For {@code @EnabledIf("com.g1.msidentiteins.support.TestDatabase#available")}. */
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
        MySQLContainer<?> mysql = start();
        registry.add("spring.datasource.url", () -> mysql.getJdbcUrl()
                + (mysql.getJdbcUrl().contains("?") ? "&" : "?") + MYSQL_TIME_PARAMS);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @SuppressWarnings("resource") // lives for the whole test JVM; stopped by the Testcontainers reaper
    private static synchronized MySQLContainer<?> start() {
        if (container == null) {
            container = new MySQLContainer<>("mysql:8.4").withDatabaseName("identity_db");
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
