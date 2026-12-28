package com.sareestore.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.auth.domain.AuthProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class RefreshCookiesTest {

  @Test
  void secureFlag_inTheLocalProfile_mayBeOff() {
    RefreshCookies cookies = new RefreshCookies(withSecureFlag(false), profiles("local"));

    assertThat(cookies.cleared().isSecure()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"prod", "test", "local,prod"})
  void secureFlag_inAnyOtherProfile_mustBeOn(String active) {
    MockEnvironment environment = profiles(active.split(",", -1));

    assertThatThrownBy(() -> new RefreshCookies(withSecureFlag(false), environment))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void secureFlag_whenOn_isSetOnTheCookie() {
    RefreshCookies cookies = new RefreshCookies(withSecureFlag(true), profiles("prod"));

    assertThat(cookies.cleared().isSecure()).isTrue();
  }

  private static MockEnvironment profiles(String... active) {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles(active);
    return environment;
  }

  private static AuthProperties withSecureFlag(boolean secure) {
    return new AuthProperties(
        Duration.ofMinutes(15), Duration.ofDays(3), Duration.ofDays(90), Duration.ZERO, secure);
  }
}
