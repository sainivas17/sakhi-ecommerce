package com.sareestore.auth.domain;

/** What a successful login or refresh gives the browser. */
public record SignIn(AccessToken accessToken, IssuedRefreshToken refreshToken) {

  public AdminUser admin() {
    return refreshToken.admin();
  }
}
