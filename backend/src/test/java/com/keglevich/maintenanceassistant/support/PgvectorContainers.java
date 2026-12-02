package com.keglevich.maintenanceassistant.support;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The database container of the integration suites: the production image, because the schema
 * needs the vector extension, and one declaration of it, so a pgvector bump edits one test file.
 *
 * <p>The tag must equal the one in ops/docker-compose.prod.yml; image-watch.sh fails when any copy
 * in the repository differs. Each suite still declares its own static container with
 * {@code @Container @ServiceConnection}, so every class gets a fresh database as before.
 */
public final class PgvectorContainers {

    /** The production image, declared as a substitute for postgres so Testcontainers accepts it. */
    public static final DockerImageName IMAGE =
            DockerImageName.parse("pgvector/pgvector:0.8.7-pg17").asCompatibleSubstituteFor("postgres");

    private PgvectorContainers() {
    }

    /** A new, not yet started container on {@link #IMAGE}; the calling suite owns its lifecycle. */
    public static PostgreSQLContainer pgvector() {
        return new PostgreSQLContainer(IMAGE);
    }
}
