package com.sareestore.common.ratelimit;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;
import java.time.Duration;

/** Too many requests; carries how long to wait, sent as {@code Retry-After}. */
public class RateLimitExceededException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private final Duration retryAfter;

  public RateLimitExceededException(Duration retryAfter) {
    super(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultDetail());
    this.retryAfter = retryAfter;
  }

  /** Whole seconds, rounded up, so a client that waits this long is let through. */
  public long retryAfterSeconds() {
    return retryAfter.plusSeconds(1).minusNanos(1).toSeconds();
  }
}
