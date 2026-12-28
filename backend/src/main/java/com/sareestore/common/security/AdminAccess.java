package com.sareestore.common.security;

/**
 * Rules for {@code @PreAuthorize}. Every endpoint under {@value #PATH_PREFIX} names one, which an
 * architecture test checks (STANDARDS §2.6).
 */
public final class AdminAccess {

  public static final String PATH_PREFIX = "/api/v1/admin";

  /** Any signed-in admin. */
  public static final String ANY_ADMIN = "hasAnyRole('OWNER', 'STAFF')";

  /** Owners only, not staff. */
  public static final String OWNER = "hasRole('OWNER')";

  /** No access token needed: login, and the calls that use the refresh cookie instead. */
  public static final String PUBLIC = "permitAll()";

  static final String[] ROLES = {"OWNER", "STAFF"};

  private AdminAccess() {}
}
