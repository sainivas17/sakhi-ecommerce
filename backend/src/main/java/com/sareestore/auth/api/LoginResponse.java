package com.sareestore.auth.api;

import com.sareestore.auth.domain.SignIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** The refresh token is not here: it travels only in its cookie. */
public record LoginResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) String accessToken,
    @Schema(requiredMode = RequiredMode.REQUIRED, description = "Seconds until it expires")
        long expiresIn,
    @Schema(requiredMode = RequiredMode.REQUIRED) AdminUserResponse user) {

  static LoginResponse from(SignIn signIn) {
    return new LoginResponse(
        signIn.accessToken().value(),
        signIn.accessToken().validFor().toSeconds(),
        AdminUserResponse.from(signIn.admin()));
  }
}
