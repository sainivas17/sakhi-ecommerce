package com.sareestore.auth.domain;

import com.sareestore.common.ratelimit.RateLimitExceededException;
import com.sareestore.common.ratelimit.TokenBucketRateLimiter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing (SPEC §11): attempts per IP and email, and failures per IP across
 * all emails.
 */
@Component
public class LoginRateLimiter {

  static final int ATTEMPTS_PER_IP_AND_EMAIL = 5;
  static final int FAILURES_PER_IP = 20;
  static final Duration PERIOD = Duration.ofMinutes(15);

  private final TokenBucketRateLimiter attemptsPerIpAndEmail;
  private final TokenBucketRateLimiter failuresPerIp;

  public LoginRateLimiter(Clock clock) {
    this.attemptsPerIpAndEmail =
        new TokenBucketRateLimiter(ATTEMPTS_PER_IP_AND_EMAIL, PERIOD, clock);
    this.failuresPerIp = new TokenBucketRateLimiter(FAILURES_PER_IP, PERIOD, clock);
  }

  /**
   * Counts an attempt before the password is checked, so parallel guesses cannot slip past. It
   * counts as a failure until {@link #recordSuccess} says otherwise. The IP comes first, so a
   * blocked one cannot fill the other limiter with made-up emails; an attempt refused for its email
   * was never made, so it is not a failure of the IP.
   */
  public void recordAttempt(String clientIp, String email) {
    failuresPerIp.acquire(clientIp);
    try {
      attemptsPerIpAndEmail.acquire(ipAndEmail(clientIp, email));
    } catch (RateLimitExceededException refused) {
      failuresPerIp.release(clientIp);
      throw refused;
    }
  }

  /** Clears the count for this IP and email, and takes back the failure counted for the IP. */
  public void recordSuccess(String clientIp, String email) {
    attemptsPerIpAndEmail.reset(ipAndEmail(clientIp, email));
    failuresPerIp.release(clientIp);
  }

  private static String ipAndEmail(String clientIp, String email) {
    return clientIp + ' ' + email;
  }
}
