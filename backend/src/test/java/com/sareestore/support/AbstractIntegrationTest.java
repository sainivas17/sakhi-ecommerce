package com.sareestore.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for integration tests: the full application on the {@code test} profile, backed by a
 * Testcontainers Postgres and MinIO, with {@code MockMvc} available for HTTP-level assertions. A
 * real server also runs on a random port, for behaviour MockMvc cannot show (such as the
 * container's error dispatch). Subclasses that add no configuration of their own share one cached
 * context.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
  PostgresTestcontainersConfiguration.class,
  MinioTestcontainersConfiguration.class,
  TestClockConfiguration.class
})
public abstract class AbstractIntegrationTest {

  /** The clock is shared by every test in the cached context. */
  @BeforeEach
  void resetClock(@Autowired MutableClock clock) {
    clock.reset();
  }
}
