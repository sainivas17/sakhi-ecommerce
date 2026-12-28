package com.sareestore.auth.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * A long-lived sign-in token. Only its hash is stored, so a leaked database cannot be used to sign
 * in.
 *
 * <p>Each login starts a family. A token is used once: refreshing revokes it and adds a successor
 * to the same family. The database allows one unrevoked token per family.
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

  private UUID familyId;

  private Instant familyStartedAt;

  private UUID rotatedFromId;

  /** For JPA. */
  protected RefreshToken() {}

  private RefreshToken(
      AdminUser adminUser,
      String tokenHash,
      Instant expiresAt,
      String userAgent,
      UUID familyId,
      Instant familyStartedAt) {
    this.adminUser = adminUser;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.userAgent = userAgent;
    this.familyId = familyId;
    this.familyStartedAt = familyStartedAt;
  }

  /** The first token of a new login. */
  public static RefreshToken startFamily(
      AdminUser adminUser,
      String tokenHash,
      Instant startedAt,
      Instant expiresAt,
      String userAgent) {
    return new RefreshToken(
        adminUser, tokenHash, expiresAt, userAgent, UUID.randomUUID(), startedAt);
  }

  /** The token that replaces this one. */
  public RefreshToken successor(String newTokenHash, Instant newExpiresAt, String newUserAgent) {
    RefreshToken next =
        new RefreshToken(
            adminUser, newTokenHash, newExpiresAt, newUserAgent, familyId, familyStartedAt);
    next.rotatedFromId = id();
    return next;
  }

  public boolean isRevoked() {
    return revokedAt != null;
  }

  public boolean isExpiredAt(Instant instant) {
    return !instant.isBefore(expiresAt);
  }

  public boolean isRotatedFrom(RefreshToken other) {
    return other.id().equals(rotatedFromId);
  }

  public boolean wasRevokedWithin(Duration period, Instant now) {
    return isRevoked() && !now.isAfter(revokedAt.plus(period));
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

  public UUID familyId() {
    return familyId;
  }

  public Instant familyStartedAt() {
    return familyStartedAt;
  }
}
