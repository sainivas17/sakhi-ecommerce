package com.sareestore.auth.api;

import com.sareestore.common.security.WebSecurityProperties;
import org.springframework.stereotype.Component;

/** Accepts a refresh only from the admin app (SPEC §7.3). Browsers always send {@code Origin}. */
@Component
public class AdminOriginCheck {

  private final String adminOrigin;

  public AdminOriginCheck(WebSecurityProperties properties) {
    this.adminOrigin = properties.adminOrigin();
  }

  /**
   * @param origin the {@code Origin} header, or null when absent
   * @throws UntrustedOriginException unless it is the admin app's
   */
  void verify(String origin) {
    if (!adminOrigin.equals(origin)) {
      throw new UntrustedOriginException();
    }
  }
}
