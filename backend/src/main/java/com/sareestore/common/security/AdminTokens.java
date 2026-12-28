package com.sareestore.common.security;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads what the admin access token says about the signed-in admin. */
public final class AdminTokens {

  private AdminTokens() {}

  public static UUID adminUserId(Jwt accessToken) {
    return UUID.fromString(accessToken.getSubject());
  }
}
