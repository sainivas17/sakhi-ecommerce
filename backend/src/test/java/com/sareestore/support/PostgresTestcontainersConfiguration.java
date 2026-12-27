package com.sareestore.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A real Postgres in Docker for integration tests (no H2, STANDARDS §2.8). The container is a bean,
 * so it lives as long as the cached Spring context and is shared by every test class that uses it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfiguration {

  /** Same major version as docker-compose.yml. */
  private static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18-alpine");

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    return new PostgreSQLContainer(POSTGRES_IMAGE);
  }
}
