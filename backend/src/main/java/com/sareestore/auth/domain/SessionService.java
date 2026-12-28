package com.sareestore.auth.domain;

import com.sareestore.auth.persistence.AdminUserRepository;
import com.sareestore.auth.persistence.RefreshTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh token rotation and reuse detection (SPEC §7.3). A session is one token family: it starts
 * at login and has one usable token at a time.
 *
 * <p>Every change locks the admin's row first, so simultaneous requests are handled in turn and
 * each sees the result of the one before.
 */
@Service
public class SessionService {

  private static final int MAX_USER_AGENT_LENGTH = 512;

  private static final Logger LOG = LoggerFactory.getLogger(SessionService.class);

  private final AdminUserRepository adminUserRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final RefreshTokenSecrets secrets;
  private final AuthProperties properties;
  private final Clock clock;

  public SessionService(
      AdminUserRepository adminUserRepository,
      RefreshTokenRepository refreshTokenRepository,
      RefreshTokenSecrets secrets,
      AuthProperties properties,
      Clock clock) {
    this.adminUserRepository = adminUserRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.secrets = secrets;
    this.properties = properties;
    this.clock = clock;
  }

  /** Starts a session for an admin whose password has been checked. */
  @Transactional
  public IssuedRefreshToken start(UUID adminUserId, String userAgent) {
    AdminUser admin = lockAdmin(adminUserId);
    Instant now = now();
    admin.recordLogin(now);
    String value = secrets.generate();
    RefreshToken token =
        RefreshToken.startFamily(
            admin, secrets.hash(value), now, expiryFor(now, now), shorten(userAgent));
    return issue(token, value, now);
  }

  /**
   * Exchanges a refresh token for a new one in the same session. The revocation made when reuse is
   * detected is kept even though the request fails.
   *
   * @throws SessionEndedException if the token can no longer be used
   */
  @Transactional(noRollbackFor = SessionEndedException.class)
  public IssuedRefreshToken rotate(String presentedValue, String userAgent) {
    RefreshToken presented = lockSessionOf(presentedValue);
    Instant now = now();
    if (!presented.adminUser().isActive()) {
      refreshTokenRepository.revokeFamily(presented.familyId(), now);
      throw new SessionEndedException();
    }
    if (presented.isRevoked() && !isRepeatWithinGrace(presented, now)) {
      endReusedSession(presented, now);
      throw new SessionEndedException();
    }
    Instant expiresAt = expiryFor(presented.familyStartedAt(), now);
    boolean unusedTooLong = !presented.isRevoked() && presented.isExpiredAt(now);
    if (unusedTooLong || !now.isBefore(expiresAt)) {
      throw new SessionEndedException();
    }
    refreshTokenRepository.revokeFamily(presented.familyId(), now);
    String value = secrets.generate();
    return issue(
        presented.successor(secrets.hash(value), expiresAt, shorten(userAgent)), value, now);
  }

  /** Ends the session the token belongs to. Does nothing if it is unknown or already over. */
  @Transactional
  public void end(String presentedValue) {
    refreshTokenRepository
        .findByTokenHash(secrets.hash(presentedValue))
        .ifPresent(this::endSession);
  }

  private void endSession(RefreshToken token) {
    lockAdmin(token.adminUser().id());
    refreshTokenRepository.revokeFamily(token.familyId(), now());
  }

  /** Reads the token only after locking its admin, so its state is current. */
  private RefreshToken lockSessionOf(String presentedValue) {
    String hash = secrets.hash(presentedValue);
    UUID adminUserId =
        refreshTokenRepository
            .findAdminUserIdByTokenHash(hash)
            .orElseThrow(SessionEndedException::new);
    lockAdmin(adminUserId);
    return refreshTokenRepository.findByTokenHash(hash).orElseThrow(SessionEndedException::new);
  }

  private AdminUser lockAdmin(UUID adminUserId) {
    return adminUserRepository
        .findByIdForUpdate(adminUserId)
        .orElseThrow(SessionEndedException::new);
  }

  /**
   * Whether this is the most recently rotated token, presented again shortly after: a second tab,
   * or a retry after a lost response. The token issued the first time is then replaced, so the
   * session still has one usable token.
   */
  private boolean isRepeatWithinGrace(RefreshToken presented, Instant now) {
    return presented.wasRevokedWithin(properties.reuseGrace(), now)
        && refreshTokenRepository
            .findByFamilyIdAndRevokedAtIsNull(presented.familyId())
            .filter(usable -> usable.isRotatedFrom(presented))
            .isPresent();
  }

  private void endReusedSession(RefreshToken presented, Instant now) {
    if (refreshTokenRepository.revokeFamily(presented.familyId(), now) > 0) {
      LOG.warn(
          "Refresh token reuse detected; session {} of admin {} revoked",
          presented.familyId(),
          presented.adminUser().id());
    }
  }

  private IssuedRefreshToken issue(RefreshToken token, String value, Instant now) {
    refreshTokenRepository.save(token);
    return new IssuedRefreshToken(
        token.adminUser(),
        value,
        Duration.between(now, token.expiresAt()),
        sessionEnd(token.familyStartedAt()));
  }

  private Instant expiryFor(Instant familyStartedAt, Instant now) {
    Instant renewed = now.plus(properties.refreshTokenLifetime());
    Instant sessionEnd = sessionEnd(familyStartedAt);
    return renewed.isBefore(sessionEnd) ? renewed : sessionEnd;
  }

  private Instant sessionEnd(Instant familyStartedAt) {
    return familyStartedAt.plus(properties.maxSessionLength());
  }

  /** Cut to microseconds, which is all Postgres stores. */
  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static String shorten(String userAgent) {
    if (userAgent == null || userAgent.length() <= MAX_USER_AGENT_LENGTH) {
      return userAgent;
    }
    return userAgent.substring(0, MAX_USER_AGENT_LENGTH);
  }
}
