package com.sareestore.auth.domain;

import java.time.Duration;

/** A signed access token and how long it is valid. */
public record AccessToken(String value, Duration validFor) {

  /** Leaves the value out, so it cannot be logged by accident. */
  @Override
  public String toString() {
    return "AccessToken[value hidden]";
  }
}
