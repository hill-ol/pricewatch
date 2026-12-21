package io.github.hillol.pricewatch;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** A real Postgres in Docker, the same version as compose.yaml, shared by every database test. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  // Static, so test classes with different setups still share one container instead of starting their own.
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgres() {
    return POSTGRES;
  }
}
