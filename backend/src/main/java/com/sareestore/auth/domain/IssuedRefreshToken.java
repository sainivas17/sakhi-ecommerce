package com.sareestore.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * A refresh token as handed to the browser: the only time its value exists outside the browser.
 *
 * @param validFor time until the token expires, for the cookie's Max-Age
 * @param sessionEndsAt when the maximum session length is reached
 */
public record IssuedRefreshToken(
    AdminUser admin, String value, Duration validFor, Instant sessionEndsAt) {

  /** Leaves the value out, so it cannot be logged by accident. */
  @Override
  public String toString() {
    return "IssuedRefreshToken[value hidden]";
  }
}
