package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.auth.domain.IssuedRefreshToken;
import com.sareestore.auth.domain.SessionEndedException;
import com.sareestore.auth.domain.SessionService;
import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.AdminAccounts;
import com.sareestore.support.MutableClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Session length, rotation and reuse detection, with committed transactions (SPEC §7.3). */
class SessionServiceIntegrationTest extends AbstractIntegrationTest {

  private static final Duration REFRESH_LIFETIME = Duration.ofDays(3);
  private static final int MAX_SESSION_DAYS = 90;
  private static final Duration GRACE = Duration.ofSeconds(10);
  private static final String BROWSER = "Browser";

  private final SessionService sessionService;
  private final MutableClock clock;
  private final JdbcTemplate jdbcTemplate;
  private final AdminAccounts accounts;

  private UUID adminId;

  @Autowired
  SessionServiceIntegrationTest(
      SessionService sessionService,
      MutableClock clock,
      JdbcTemplate jdbcTemplate,
      PasswordEncoder passwordEncoder) {
    this.sessionService = sessionService;
    this.clock = clock;
    this.jdbcTemplate = jdbcTemplate;
    this.accounts = new AdminAccounts(jdbcTemplate, passwordEncoder);
  }

  @BeforeEach
  void addAdmin() {
    adminId = accounts.add("owner@example.com", "OWNER");
  }

  @AfterEach
  void deleteAdmins() {
    accounts.deleteAll();
  }

  @Test
  void rotate_justBeforeThreeDaysWithoutUse_renewsTheTokenForThreeDays() {
    IssuedRefreshToken first = login();
    clock.advance(REFRESH_LIFETIME.minusSeconds(1));

    IssuedRefreshToken second = rotate(first);

    assertThat(second.value()).isNotEqualTo(first.value());
    assertThat(second.validFor()).isEqualTo(REFRESH_LIFETIME);
  }

  @Test
  void rotate_afterThreeDaysWithoutUse_isRefused() {
    IssuedRefreshToken token = login();

    clock.advance(REFRESH_LIFETIME);

    assertEnded(token);
  }

  @Test
  void rotate_withDailyUse_worksUntilNinetyDaysAfterLogin() {
    IssuedRefreshToken token = login();
    for (int day = 1; day < MAX_SESSION_DAYS; day++) {
      clock.advance(Duration.ofDays(1));
      token = rotate(token);
    }

    clock.advance(Duration.ofDays(1));

    assertEnded(token);
  }

  @Test
  void rotate_nearTheNinetyDayLimit_neverIssuesATokenThatOutlivesTheSession() {
    IssuedRefreshToken token = login();
    for (int day = 1; day < MAX_SESSION_DAYS; day++) {
      clock.advance(Duration.ofDays(1));
      token = rotate(token);
    }

    assertThat(token.validFor()).isEqualTo(Duration.ofDays(1));
    assertThat(clock.instant().plus(token.validFor())).isEqualTo(token.sessionEndsAt());
  }

  @Test
  void rotate_withTheLastRotatedTokenInsideTheGrace_continuesTheSession() {
    IssuedRefreshToken first = login();
    rotate(first);
    clock.advance(GRACE);

    IssuedRefreshToken repeated = rotate(first);

    assertThatCode(() -> rotate(repeated)).doesNotThrowAnyException();
    assertThat(familyCount()).isEqualTo(1);
  }

  @Test
  void rotate_repeatedSeveralTimesInsideTheGrace_worksEachTime() {
    IssuedRefreshToken first = login();
    rotate(first);
    rotate(first);

    assertThatCode(() -> rotate(first)).doesNotThrowAnyException();
  }

  /** The session keeps one usable token, so a copy of the first replacement counts as reuse. */
  @Test
  void rotate_withAReplacementThatTheGraceSuperseded_endsTheSession() {
    IssuedRefreshToken first = login();
    IssuedRefreshToken superseded = rotate(first);
    IssuedRefreshToken current = rotate(first);

    assertEnded(superseded);

    assertEnded(current);
  }

  @Test
  void rotate_insideTheGrace_doesNotExtendTheGrace() {
    IssuedRefreshToken first = login();
    rotate(first);
    clock.advance(GRACE);
    rotate(first);
    clock.advance(Duration.ofSeconds(1));

    assertEnded(first);
  }

  @Test
  void rotate_withARotatedTokenAfterTheGrace_endsTheSession() {
    IssuedRefreshToken first = login();
    IssuedRefreshToken second = rotate(first);
    clock.advance(GRACE.plusMillis(1));

    assertEnded(first);

    assertEnded(second);
  }

  @Test
  void rotate_withAnOlderTokenInsideTheGrace_endsTheSession() {
    IssuedRefreshToken first = login();
    IssuedRefreshToken second = rotate(first);
    IssuedRefreshToken third = rotate(second);

    assertEnded(first);

    assertEnded(third);
  }

  @Test
  void rotate_withARotatedTokenThatHasAlsoExpired_stillEndsTheSession() {
    IssuedRefreshToken first = login();
    clock.advance(Duration.ofDays(2));
    IssuedRefreshToken second = rotate(first);
    clock.advance(Duration.ofDays(2));

    assertEnded(first);

    assertEnded(second);
  }

  @Test
  void rotate_whenReuseEndsOneSession_leavesTheOtherDeviceSignedIn() {
    IssuedRefreshToken phone = login();
    IssuedRefreshToken laptop = login();
    rotate(phone);
    clock.advance(GRACE.plusSeconds(1));

    assertEnded(phone);

    assertThatCode(() -> rotate(laptop)).doesNotThrowAnyException();
  }

  @Test
  void start_twiceForOneAdmin_givesTwoIndependentSessions() {
    IssuedRefreshToken phone = login();
    IssuedRefreshToken laptop = login();

    assertThatCode(() -> rotate(phone)).doesNotThrowAnyException();
    assertThatCode(() -> rotate(laptop)).doesNotThrowAnyException();
    assertThat(familyCount()).isEqualTo(2);
  }

  @Test
  void end_revokesOnlyThatDevice() {
    IssuedRefreshToken phone = login();
    IssuedRefreshToken laptop = login();

    sessionService.end(phone.value());

    assertEnded(phone);
    assertThatCode(() -> rotate(laptop)).doesNotThrowAnyException();
  }

  @Test
  void end_rightAfterARotation_cannotBeUndoneThroughTheGrace() {
    IssuedRefreshToken first = login();
    IssuedRefreshToken second = rotate(first);

    sessionService.end(second.value());

    assertEnded(first);
  }

  @Test
  void end_withAnUnknownToken_doesNothing() {
    IssuedRefreshToken token = login();

    sessionService.end("unknown");

    assertThatCode(() -> rotate(token)).doesNotThrowAnyException();
  }

  @Test
  void rotate_whenAdminWasDeactivated_endsTheSession() {
    IssuedRefreshToken token = login();
    accounts.deactivate(adminId);

    assertEnded(token);

    assertThat(usableTokenCount()).isZero();
  }

  @Test
  void rotate_withAnUnknownToken_isRefused() {
    assertThatThrownBy(() -> sessionService.rotate("unknown", BROWSER))
        .isInstanceOf(SessionEndedException.class);
  }

  @Test
  void rotate_simultaneouslyWithTheSameToken_succeedsForAllAndLeavesOneUsableToken()
      throws Exception {
    IssuedRefreshToken token = login();
    int tabs = 4;
    List<Future<IssuedRefreshToken>> results = new ArrayList<>();
    try (ExecutorService executor = Executors.newFixedThreadPool(tabs)) {
      for (int tab = 0; tab < tabs; tab++) {
        results.add(executor.submit(() -> rotate(token)));
      }
    }

    for (Future<IssuedRefreshToken> result : results) {
      assertThat(result.get().value()).isNotBlank();
    }
    assertThat(usableTokenCount()).isEqualTo(1);
  }

  @Test
  void start_storesOnlyAHashAndAShortenedUserAgentAndRecordsTheLogin() {
    IssuedRefreshToken token = sessionService.start(adminId, "x".repeat(600));

    assertThat(jdbcTemplate.queryForObject("select token_hash from refresh_token", String.class))
        .isNotEqualTo(token.value())
        .hasSize(64);
    assertThat(
            jdbcTemplate.queryForObject(
                "select length(user_agent) from refresh_token", Integer.class))
        .isEqualTo(512);
    assertThat(
            jdbcTemplate.queryForObject(
                "select last_login_at is not null from admin_user", Boolean.class))
        .isTrue();
  }

  private IssuedRefreshToken login() {
    return sessionService.start(adminId, BROWSER);
  }

  private IssuedRefreshToken rotate(IssuedRefreshToken token) {
    return sessionService.rotate(token.value(), BROWSER);
  }

  private void assertEnded(IssuedRefreshToken token) {
    assertThatThrownBy(() -> rotate(token)).isInstanceOf(SessionEndedException.class);
  }

  private Integer familyCount() {
    return jdbcTemplate.queryForObject(
        "select count(distinct family_id) from refresh_token", Integer.class);
  }

  private Integer usableTokenCount() {
    return jdbcTemplate.queryForObject(
        "select count(*) from refresh_token where revoked_at is null", Integer.class);
  }
}
