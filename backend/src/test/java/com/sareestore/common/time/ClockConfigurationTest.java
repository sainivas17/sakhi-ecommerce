package com.sareestore.common.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ClockConfigurationTest {

  @Test
  void clock_isInUtc() {
    assertThat(new ClockConfiguration().clock().getZone()).isEqualTo(ZoneOffset.UTC);
  }
}
