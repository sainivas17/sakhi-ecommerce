package com.sareestore.auth.domain;

import jakarta.validation.constraints.Email;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The first admin's sign-in details; blank when not configured. The password is checked by {@link
 * BootstrapAdminService} rather than by an annotation, because a failed binding prints the value.
 */
@Validated
@ConfigurationProperties("sareestore.bootstrap-admin")
public record BootstrapAdminProperties(@Email String email, String password) {

  /** Leaves the password out. */
  @Override
  public String toString() {
    return "BootstrapAdminProperties[password hidden]";
  }
}
