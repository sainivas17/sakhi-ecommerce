package com.sareestore.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.sareestore.support.MutableClock;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class TokenBucketRateLimiterTest {

  private static final String KEY = "key";

  private final MutableClock clock = new MutableClock();
  private final TokenBucketRateLimiter limiter =
      new TokenBucketRateLimiter(2, Duration.ofMinutes(1), clock);

  @Test
  void acquire_whenEmpty_saysHowLongToWait() {
    limiter.acquire(KEY);
    limiter.acquire(KEY);
    clock.advance(Duration.ofMillis(500));

    RateLimitExceededException refused =
        catchThrowableOfType(RateLimitExceededException.class, () -> limiter.acquire(KEY));

    assertThat(refused.retryAfterSeconds()).isEqualTo(30);
  }

  @Test
  void acquire_afterWaiting_getsOneMoreToken() {
    limiter.acquire(KEY);
    limiter.acquire(KEY);
    clock.advance(Duration.ofSeconds(30));
    limiter.acquire(KEY);

    assertThatThrownBy(() -> limiter.acquire(KEY)).isInstanceOf(RateLimitExceededException.class);
  }

  @Test
  void release_neverExceedsTheCapacity() {
    limiter.release(KEY);
    limiter.acquire(KEY);
    limiter.acquire(KEY);

    assertThatThrownBy(() -> limiter.acquire(KEY)).isInstanceOf(RateLimitExceededException.class);
  }

  @Test
  void acquire_withVeryManyKeys_forgetsTheLeastRecentlyUsed() {
    limiter.acquire(KEY);
    limiter.acquire(KEY);

    for (int other = 0; other < TokenBucketRateLimiter.MAX_KEYS; other++) {
      limiter.acquire("other-" + other);
    }

    assertThat(limiter.trackedKeys()).isEqualTo(TokenBucketRateLimiter.MAX_KEYS);
    assertThatCode(() -> limiter.acquire(KEY)).doesNotThrowAnyException();
  }
}
