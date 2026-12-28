package com.sareestore.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebSecurityPropertiesTest {

  private static final String ORIGIN = "https://admin.example.com";
  private static final String PROXIES = "10.0.0.0/8";

  @ParameterizedTest
  @ValueSource(strings = {"10.0.0.0/8", "10.0.0.1/32, 10.0.0.2/32", "fd00::/8,127.0.0.1/32"})
  void trustedProxies_asCidrRanges_areAccepted(String proxies) {
    assertThat(isValid(ORIGIN, proxies)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "10.0.0.1", "10.0.0.1,10.0.0.2", ".*"})
  void trustedProxies_inAnyOtherForm_areRejected(String proxies) {
    assertThat(isValid(ORIGIN, proxies)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://localhost:5173", "https://admin.example.com"})
  void origins_withSchemeAndHost_areAccepted(String origin) {
    assertThat(isValid(origin, PROXIES)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "*", "admin.example.com", "https://admin.example.com/"})
  void origins_inAnyOtherForm_areRejected(String origin) {
    assertThat(isValid(origin, PROXIES)).isFalse();
  }

  private static boolean isValid(String origin, String proxies) {
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      WebSecurityProperties properties =
          new WebSecurityProperties(List.of(origin), origin, proxies);
      return factory.getValidator().validate(properties).isEmpty();
    }
  }
}
