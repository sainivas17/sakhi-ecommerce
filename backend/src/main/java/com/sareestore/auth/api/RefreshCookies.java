package com.sareestore.auth.api;

import com.sareestore.auth.domain.AuthProperties;
import com.sareestore.auth.domain.IssuedRefreshToken;
import java.time.Duration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** The cookie that carries the refresh token (SPEC §7.3). */
@Component
public class RefreshCookies {

  static final String NAME = "admin_refresh_token";

  private static final String SAME_SITE = "Strict";

  /** The only profile that may send the cookie over plain HTTP. */
  private static final String INSECURE_COOKIE_PROFILE = "local & !prod";

  private final boolean secure;

  /**
   * Reads the Secure flag from configuration.
   *
   * @throws IllegalStateException if the Secure flag is off outside the local profile
   */
  public RefreshCookies(AuthProperties properties, Environment environment) {
    this.secure = properties.refreshCookieSecure();
    if (!secure && !environment.acceptsProfiles(Profiles.of(INSECURE_COOKIE_PROFILE))) {
      throw new IllegalStateException(
          "sareestore.auth.refresh-cookie-secure may be false only in the local profile");
    }
  }

  ResponseCookie carrying(IssuedRefreshToken token) {
    return cookie(token.value(), token.validFor());
  }

  /** Tells the browser to delete the cookie. */
  ResponseCookie cleared() {
    return cookie("", Duration.ZERO);
  }

  private ResponseCookie cookie(String value, Duration maxAge) {
    return ResponseCookie.from(NAME, value)
        .httpOnly(true)
        .secure(secure)
        .sameSite(SAME_SITE)
        .path(AuthController.PATH)
        .maxAge(maxAge)
        .build();
  }
}
