package com.sareestore.common.openapi;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** Describes the admin access token in the OpenAPI document (SPEC §7.3). */
@Configuration(proxyBeanMethods = false)
@SecurityScheme(
    name = OpenApiConfiguration.ACCESS_TOKEN,
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT")
public class OpenApiConfiguration {

  /** For {@code @SecurityRequirement} on admin endpoints. */
  public static final String ACCESS_TOKEN = "accessToken";
}
