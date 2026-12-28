package com.sareestore.auth.api;

import com.sareestore.auth.domain.AccessToken;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** A new access token. The new refresh token travels only in its cookie. */
public record RefreshResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) String accessToken,
    @Schema(requiredMode = RequiredMode.REQUIRED, description = "Seconds until it expires")
        long expiresIn) {

  static RefreshResponse from(AccessToken accessToken) {
    return new RefreshResponse(accessToken.value(), accessToken.validFor().toSeconds());
  }
}
