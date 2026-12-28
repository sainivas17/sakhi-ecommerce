package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.auth.domain.LoginRateLimiter;
import com.sareestore.common.ratelimit.RateLimitExceededException;
import com.sareestore.support.MutableClock;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

  private static final String IP = "203.0.113.1";
  private static final String EMAIL = "owner@example.com";
  private static final int ATTEMPTS_PER_EMAIL = 5;
  private static final int FAILURES_PER_IP = 20;

  private final MutableClock clock = new MutableClock();
  private final LoginRateLimiter rateLimiter = new LoginRateLimiter(clock);

  @Test
  void recordAttempt_sixthForOneIpAndEmail_isRefused() {
    fail(ATTEMPTS_PER_EMAIL, EMAIL);

    assertRefused(IP, EMAIL);
  }

  @Test
  void recordAttempt_fromAnotherIp_isAllowed() {
    fail(ATTEMPTS_PER_EMAIL, EMAIL);

    assertThatCode(() -> rateLimiter.recordAttempt("203.0.113.2", EMAIL))
        .doesNotThrowAnyException();
  }

  @Test
  void recordAttempt_afterFifteenMinutes_isAllowedAgain() {
    fail(ATTEMPTS_PER_EMAIL, EMAIL);
    clock.advance(Duration.ofMinutes(15));

    assertThatCode(() -> fail(ATTEMPTS_PER_EMAIL, EMAIL)).doesNotThrowAnyException();
  }

  @Test
  void recordSuccess_clearsTheCounterForThatIpAndEmail() {
    fail(ATTEMPTS_PER_EMAIL - 1, EMAIL);
    succeed(EMAIL);

    assertThatCode(() -> fail(ATTEMPTS_PER_EMAIL, EMAIL)).doesNotThrowAnyException();
  }

  @Test
  void recordAttempt_afterTwentyFailuresAcrossEmails_isRefusedForAnyEmail() {
    for (int attempt = 0; attempt < FAILURES_PER_IP; attempt++) {
      fail(1, "user" + attempt + "@example.com");
    }

    assertRefused(IP, "another@example.com");
  }

  @Test
  void recordSuccess_isNotCountedAsAFailureForTheIp() {
    for (int login = 0; login < FAILURES_PER_IP * 2; login++) {
      succeed(EMAIL);
    }

    assertThatCode(() -> rateLimiter.recordAttempt(IP, EMAIL)).doesNotThrowAnyException();
  }

  @Test
  void recordSuccess_keepsEarlierFailuresOfTheIp() {
    for (int attempt = 0; attempt < FAILURES_PER_IP - 1; attempt++) {
      fail(1, "user" + attempt + "@example.com");
    }
    succeed(EMAIL);
    fail(1, "last@example.com");

    assertRefused(IP, "another@example.com");
  }

  @Test
  void recordAttempt_refusedForItsEmail_isNotCountedAsAFailureForTheIp() {
    fail(ATTEMPTS_PER_EMAIL, EMAIL);
    for (int attempt = 0; attempt < FAILURES_PER_IP; attempt++) {
      assertRefused(IP, EMAIL);
    }

    assertThatCode(() -> rateLimiter.recordAttempt(IP, "another@example.com"))
        .doesNotThrowAnyException();
  }

  @Test
  void recordAttempt_refusedForItsIp_doesNotUseUpTheEmailsAttempts() {
    for (int attempt = 0; attempt < FAILURES_PER_IP; attempt++) {
      fail(1, "user" + attempt + "@example.com");
    }
    for (int attempt = 0; attempt < ATTEMPTS_PER_EMAIL; attempt++) {
      assertRefused(IP, EMAIL);
    }
    // Long enough for one more attempt from the IP, but not for one more with a used-up email.
    clock.advance(Duration.ofSeconds(45));

    assertThatCode(() -> rateLimiter.recordAttempt(IP, EMAIL)).doesNotThrowAnyException();
  }

  private void fail(int times, String email) {
    for (int attempt = 0; attempt < times; attempt++) {
      rateLimiter.recordAttempt(IP, email);
    }
  }

  private void succeed(String email) {
    rateLimiter.recordAttempt(IP, email);
    rateLimiter.recordSuccess(IP, email);
  }

  private void assertRefused(String ip, String email) {
    assertThatThrownBy(() -> rateLimiter.recordAttempt(ip, email))
        .isInstanceOf(RateLimitExceededException.class);
  }
}
