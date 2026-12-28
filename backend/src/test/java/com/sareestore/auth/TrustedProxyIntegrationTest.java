package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.ForwardedLogins;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/** The limit follows the address reported by a trusted proxy (SPEC §11). */
@TestPropertySource(
    properties = {
      "server.forward-headers-strategy=native",
      "sareestore.web.trusted-proxies=127.0.0.1/32"
    })
class TrustedProxyIntegrationTest extends AbstractIntegrationTest {

  private final ForwardedLogins logins;

  TrustedProxyIntegrationTest(@LocalServerPort int port) {
    this.logins = new ForwardedLogins(port);
  }

  @Test
  void login_throughATrustedProxy_isLimitedByTheForwardedAddress() throws Exception {
    logins.exhaust("198.51.100.1");

    assertThat(logins.attempt("198.51.100.1")).isEqualTo(429);
    assertThat(logins.attempt("198.51.100.2")).isEqualTo(401);
  }
}
