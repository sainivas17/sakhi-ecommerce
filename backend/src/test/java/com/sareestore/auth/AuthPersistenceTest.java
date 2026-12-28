package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.auth.domain.AdminRole;
import com.sareestore.auth.domain.AdminUser;
import com.sareestore.auth.domain.RefreshToken;
import com.sareestore.auth.persistence.AdminUserRepository;
import com.sareestore.auth.persistence.RefreshTokenRepository;
import com.sareestore.support.AbstractPersistenceTest;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AuthPersistenceTest extends AbstractPersistenceTest {

  private final AdminUserRepository adminUserRepository;
  private final RefreshTokenRepository refreshTokenRepository;

  @Autowired
  AuthPersistenceTest(
      EntityManager entityManager,
      AdminUserRepository adminUserRepository,
      RefreshTokenRepository refreshTokenRepository) {
    super(entityManager);
    this.adminUserRepository = adminUserRepository;
    this.refreshTokenRepository = refreshTokenRepository;
  }

  @Test
  void adminUser_whenSaved_isReloadedWithALowercaseEmail() {
    AdminUser saved =
        adminUserRepository.save(
            new AdminUser("Owner@Example.com", "hashed", "Owner", AdminRole.OWNER));
    flushAndClear();

    AdminUser reloaded = adminUserRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.email()).isEqualTo("owner@example.com");
    assertThat(reloaded.passwordHash()).isEqualTo("hashed");
    assertThat(reloaded.name()).isEqualTo("Owner");
    assertThat(reloaded.role()).isEqualTo(AdminRole.OWNER);
    assertThat(reloaded.isActive()).isTrue();
    assertThat(reloaded.lastLoginAt()).isNull();
  }

  @Test
  void refreshToken_whenSaved_isReloadedWithItsAdmin() {
    AdminUser admin =
        adminUserRepository.save(
            new AdminUser("staff@example.com", "hashed", "Staff", AdminRole.STAFF));
    Instant startedAt = Instant.parse("2027-01-29T00:00:00Z");
    Instant expiresAt = Instant.parse("2027-02-01T00:00:00Z");
    RefreshToken saved =
        refreshTokenRepository.save(
            RefreshToken.startFamily(admin, "token-hash", startedAt, expiresAt, "Browser"));
    flushAndClear();

    RefreshToken reloaded = refreshTokenRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.adminUser().id()).isEqualTo(admin.id());
    assertThat(reloaded.tokenHash()).isEqualTo("token-hash");
    assertThat(reloaded.expiresAt()).isEqualTo(expiresAt);
    assertThat(reloaded.userAgent()).isEqualTo("Browser");
    assertThat(reloaded.revokedAt()).isNull();
    assertThat(reloaded.familyId()).isEqualTo(saved.familyId());
    assertThat(reloaded.familyStartedAt()).isEqualTo(startedAt);
  }
}
