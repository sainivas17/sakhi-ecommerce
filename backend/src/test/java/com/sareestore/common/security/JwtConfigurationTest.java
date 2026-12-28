package com.sareestore.common.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtConfigurationTest {

  private final JwtConfiguration configuration = new JwtConfiguration();

  @Test
  void jwtEncoder_whenSecretIsTooShort_failsWithoutRevealingIt() {
    String secret = "s".repeat(JwtConfiguration.MIN_SECRET_BYTES - 1);

    assertThatThrownBy(() -> configuration.jwtEncoder(new JwtProperties(secret)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("JWT_SECRET")
        .hasMessageNotContaining(secret);
  }

  @Test
  void jwtEncoder_whenSecretIsMissing_fails() {
    assertThatThrownBy(() -> configuration.jwtEncoder(new JwtProperties(null)))
        .isInstanceOf(IllegalStateException.class);
  }
}
