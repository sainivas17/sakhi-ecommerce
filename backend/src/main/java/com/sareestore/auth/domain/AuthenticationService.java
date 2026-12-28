package com.sareestore.auth.domain;

import com.sareestore.auth.persistence.AdminUserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Signs admins in and out (SPEC §7.3). */
@Service
public class AuthenticationService {

  private final AdminUserRepository adminUserRepository;
  private final PasswordEncoder passwordEncoder;
  private final LoginRateLimiter rateLimiter;
  private final SessionService sessionService;
  private final AccessTokenService accessTokenService;
  private final String unknownAdminHash;

  public AuthenticationService(
      AdminUserRepository adminUserRepository,
      PasswordEncoder passwordEncoder,
      LoginRateLimiter rateLimiter,
      SessionService sessionService,
      AccessTokenService accessTokenService,
      RefreshTokenSecrets secrets) {
    this.adminUserRepository = adminUserRepository;
    this.passwordEncoder = passwordEncoder;
    this.rateLimiter = rateLimiter;
    this.sessionService = sessionService;
    this.accessTokenService = accessTokenService;
    this.unknownAdminHash = passwordEncoder.encode(secrets.generate());
  }

  /**
   * Not transactional itself: checking a password is slow on purpose and should not hold a database
   * connection.
   *
   * @throws InvalidCredentialsException if the email is unknown, the password is wrong or the admin
   *     is inactive
   */
  public SignIn login(String email, String password, String clientIp, String userAgent) {
    String normalisedEmail = AdminUser.normaliseEmail(email);
    rateLimiter.recordAttempt(clientIp, normalisedEmail);
    AdminUser admin = authenticate(normalisedEmail, password);
    IssuedRefreshToken refreshToken = sessionService.start(admin.id(), userAgent);
    rateLimiter.recordSuccess(clientIp, normalisedEmail);
    return signIn(refreshToken);
  }

  public SignIn refresh(String refreshToken, String userAgent) {
    return signIn(sessionService.rotate(refreshToken, userAgent));
  }

  public void logout(String refreshToken) {
    sessionService.end(refreshToken);
  }

  /**
   * The signed-in admin.
   *
   * @throws SessionEndedException if they were deactivated after their access token was issued
   */
  @Transactional(readOnly = true)
  public AdminUser currentAdmin(UUID adminUserId) {
    return adminUserRepository
        .findById(adminUserId)
        .filter(AdminUser::isActive)
        .orElseThrow(SessionEndedException::new);
  }

  /** Always checks one hash, so an unknown email takes as long as a wrong password. */
  private AdminUser authenticate(String email, String password) {
    Optional<AdminUser> admin = adminUserRepository.findByEmail(email);
    String hash = admin.map(AdminUser::passwordHash).orElse(unknownAdminHash);
    boolean passwordMatches = passwordEncoder.matches(password, hash);
    return admin
        .filter(found -> passwordMatches && found.isActive())
        .orElseThrow(InvalidCredentialsException::new);
  }

  private SignIn signIn(IssuedRefreshToken refreshToken) {
    AccessToken accessToken =
        accessTokenService.issue(refreshToken.admin(), refreshToken.sessionEndsAt());
    return new SignIn(accessToken, refreshToken);
  }
}
