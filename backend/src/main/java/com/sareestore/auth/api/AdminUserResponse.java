package com.sareestore.auth.api;

import com.sareestore.auth.domain.AdminRole;
import com.sareestore.auth.domain.AdminUser;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

/** The signed-in admin. */
public record AdminUserResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String email,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(requiredMode = RequiredMode.REQUIRED) AdminRole role) {

  static AdminUserResponse from(AdminUser admin) {
    return new AdminUserResponse(admin.id(), admin.email(), admin.name(), admin.role());
  }
}
