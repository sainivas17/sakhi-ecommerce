package com.sareestore.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Committed admin rows for tests of real sign-ins, which cannot run in a rolled-back transaction.
 */
public final class AdminAccounts {

  public static final String PASSWORD = "correct-password";

  private final JdbcTemplate jdbcTemplate;
  private final PasswordEncoder passwordEncoder;

  public AdminAccounts(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
    this.jdbcTemplate = jdbcTemplate;
    this.passwordEncoder = passwordEncoder;
  }

  /** Adds an active admin who signs in with {@link #PASSWORD}. */
  public UUID add(String email, String role) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into admin_user (id, email, password_hash, name, role, created_at, updated_at)
        values (?, ?, ?, 'Admin', ?, now(), now())
        """,
        id,
        email,
        passwordEncoder.encode(PASSWORD),
        role);
    return id;
  }

  public void deactivate(UUID id) {
    jdbcTemplate.update("update admin_user set is_active = false where id = ?", id);
  }

  public void deleteAll() {
    jdbcTemplate.update("delete from refresh_token");
    jdbcTemplate.update("delete from audit_log");
    jdbcTemplate.update("delete from admin_user");
  }
}
