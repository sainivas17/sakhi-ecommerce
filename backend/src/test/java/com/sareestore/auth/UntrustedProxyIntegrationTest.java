package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.ForwardedLogins;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/** A caller that is not a trusted proxy cannot dodge the limit with a forged address (SPEC §11). */
@TestPropertySource(
    properties = {
      "server.forward-headers-strategy=native",
      "sareestore.web.trusted-proxies=203.0.113.0/24"
    })
class UntrustedProxyIntegrationTest extends AbstractIntegrationTest {

  private final ForwardedLogins logins;

  UntrustedProxyIntegrationTest(@LocalServerPort int port) {
    this.logins = new ForwardedLogins(port);
  }

  @Test
  void login_withAForwardedAddressFromAnUntrustedPeer_isLimitedByTheRealAddress() throws Exception {
    logins.exhaust("198.51.100.1");

    assertThat(logins.attempt("198.51.100.1")).isEqualTo(429);
    assertThat(logins.attempt("198.51.100.2")).isEqualTo(429);
  }
}
