package com.sareestore.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * In-memory token buckets, one per key (SPEC §11). A bucket starts full and refills evenly: with 5
 * per 15 minutes, five requests pass at once and then one more every 3 minutes.
 *
 * <p>Memory is bounded: beyond {@value #MAX_KEYS} keys the least recently used bucket is dropped,
 * which only makes the limit more lenient for that key.
 */
public final class TokenBucketRateLimiter {

  static final int MAX_KEYS = 10_000;

  private static final int INITIAL_KEYS = 16;
  private static final float LOAD_FACTOR = 0.75f;

  private final int capacity;
  private final Duration period;
  private final Clock clock;

  /** Ordered from least to most recently used. */
  private final Map<String, Bucket> buckets = new LinkedHashMap<>(INITIAL_KEYS, LOAD_FACTOR, true);

  public TokenBucketRateLimiter(int capacity, Duration period, Clock clock) {
    this.capacity = capacity;
    this.period = period;
    this.clock = clock;
  }

  /**
   * Takes one token.
   *
   * @throws RateLimitExceededException if the bucket is empty
   */
  public synchronized void acquire(String key) {
    Bucket bucket = refilled(key);
    if (bucket.tokens() < 1) {
      throw new RateLimitExceededException(timeUntilOneToken(bucket));
    }
    store(key, bucket.tokens() - 1);
  }

  /** Puts one token back. */
  public synchronized void release(String key) {
    store(key, Math.min(capacity, refilled(key).tokens() + 1));
  }

  /** Fills the bucket again. */
  public synchronized void reset(String key) {
    buckets.remove(key);
  }

  synchronized int trackedKeys() {
    return buckets.size();
  }

  private Bucket refilled(String key) {
    Instant now = clock.instant();
    Bucket bucket = buckets.get(key);
    if (bucket == null) {
      return new Bucket(capacity, now);
    }
    double elapsed = Math.max(0, Duration.between(bucket.updatedAt(), now).toMillis());
    double tokens = bucket.tokens() + elapsed * capacity / period.toMillis();
    return new Bucket(Math.min(capacity, tokens), now);
  }

  private void store(String key, double tokens) {
    buckets.put(key, new Bucket(tokens, clock.instant()));
    if (buckets.size() > MAX_KEYS) {
      Iterator<String> leastRecentlyUsed = buckets.keySet().iterator();
      leastRecentlyUsed.next();
      leastRecentlyUsed.remove();
    }
  }

  private Duration timeUntilOneToken(Bucket bucket) {
    double millis = (1 - bucket.tokens()) * period.toMillis() / capacity;
    return Duration.ofMillis((long) Math.ceil(millis));
  }

  private record Bucket(double tokens, Instant updatedAt) {}
}
