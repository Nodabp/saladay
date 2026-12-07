package com.saladay.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for tests that need a real PostgreSQL. The whole class is skipped
 * (not failed) when no Docker environment is available.
 * <p>
 * One container is shared by all test classes of the JVM (singleton pattern, stopped by
 * Testcontainers' Ryuk at the end). A per-class {@code @Container} would be restarted on a new
 * port for each class while Spring keeps reusing the cached application context.
 * Tests must therefore not depend on a pristine database: create your own rows.
 */
@Testcontainers(disabledWithoutDocker = true)
public abstract class PostgresContainerSupport {

    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    static {
        POSTGRES.start();
    }
}
