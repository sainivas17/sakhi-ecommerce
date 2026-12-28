package com.sareestore.auth.api;

import com.sareestore.auth.domain.PasswordPolicy;
import com.sareestore.common.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank @Email @Size(max = LoginRequest.MAX_EMAIL_LENGTH) String email,
    @NotBlank @MaxUtf8Bytes(PasswordPolicy.MAX_BYTES) String password) {

  /** The longest address SMTP allows. */
  static final int MAX_EMAIL_LENGTH = 254;

  /** Leaves the values out, so they cannot be logged by accident. */
  @Override
  public String toString() {
    return "LoginRequest[values hidden]";
  }
}
