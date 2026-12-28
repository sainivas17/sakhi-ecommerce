package com.sareestore.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The key that signs access tokens. Checked by {@link JwtConfiguration} rather than by an
 * annotation, because a failed binding prints the value.
 */
@ConfigurationProperties("sareestore.jwt")
public record JwtProperties(String secret) {

  /** Leaves the secret out. */
  @Override
  public String toString() {
    return "JwtProperties[secret hidden]";
  }
}
