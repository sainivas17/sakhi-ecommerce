package com.sareestore.common.entity;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Entity timestamps come from the injected {@link Clock}, like all other time (STANDARDS §2.4). */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class AuditingConfiguration {

  /** Cut to microseconds, which is all Postgres stores, so saved and reloaded values are equal. */
  @Bean
  DateTimeProvider auditingDateTimeProvider(Clock clock) {
    return () -> Optional.of(clock.instant().truncatedTo(ChronoUnit.MICROS));
  }
}
