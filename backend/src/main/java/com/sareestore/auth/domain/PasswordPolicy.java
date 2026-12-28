package com.sareestore.auth.domain;

import java.nio.charset.StandardCharsets;

/** What an admin password must look like (SPEC §11). */
public final class PasswordPolicy {

  public static final int MIN_CHARACTERS = 10;

  /** BCrypt ignores everything after this many bytes. */
  public static final int MAX_BYTES = 72;

  private PasswordPolicy() {}

  public static boolean accepts(String password) {
    return password.length() >= MIN_CHARACTERS
        && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
  }
}
