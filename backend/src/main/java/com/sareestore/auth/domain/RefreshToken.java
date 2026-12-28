package com.sareestore.auth.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Instant;

/**
 * A long-lived sign-in token. Only its hash is stored, so a leaked database cannot be used to sign
 * in.
 */
@Entity
public class RefreshToken extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "admin_user_id")
  private AdminUser adminUser;

  private String tokenHash;

  private Instant expiresAt;

  private Instant revokedAt;

  private String userAgent;

  /** For JPA. */
  protected RefreshToken() {}

  public RefreshToken(AdminUser adminUser, String tokenHash, Instant expiresAt, String userAgent) {
    this.adminUser = adminUser;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.userAgent = userAgent;
  }

  public AdminUser adminUser() {
    return adminUser;
  }

  public String tokenHash() {
    return tokenHash;
  }

  public Instant expiresAt() {
    return expiresAt;
  }

  public Instant revokedAt() {
    return revokedAt;
  }

  public String userAgent() {
    return userAgent;
  }
}
