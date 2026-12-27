package com.sareestore.common.time;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The single source of time for the application. Inject {@link Clock} and call {@code
 * Instant.now(clock)}; tests replace this bean with a controllable clock (STANDARDS §2.4).
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfiguration {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
