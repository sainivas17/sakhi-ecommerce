package com.sareestore.auth.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.Locale;

/** Someone who can sign in to the admin portal. */
@Entity
public class AdminUser extends BaseEntity {

  private String email;

  private String passwordHash;

  private String name;

  @Enumerated(EnumType.STRING)
  private AdminRole role;

  @Column(name = "is_active")
  private boolean active;

  private Instant lastLoginAt;

  /** For JPA. */
  protected AdminUser() {}

  public AdminUser(String email, String passwordHash, String name, AdminRole role) {
    this.email = email.toLowerCase(Locale.ROOT);
    this.passwordHash = passwordHash;
    this.name = name;
    this.role = role;
    this.active = true;
  }

  public String email() {
    return email;
  }

  public String passwordHash() {
    return passwordHash;
  }

  public String name() {
    return name;
  }

  public AdminRole role() {
    return role;
  }

  public boolean isActive() {
    return active;
  }

  public Instant lastLoginAt() {
    return lastLoginAt;
  }
}
