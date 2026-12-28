package com.sareestore.common.error;

import java.util.Map;

/**
 * Base class for domain failures. Each feature throws a specific subclass (for example {@code
 * ProductNotAvailableException}); the global handler turns it into Problem Details with its {@link
 * ErrorCode}.
 *
 * <p>The message becomes the response {@code detail}, so it must be safe to show to a client and
 * must never contain personal data.
 */
public abstract class ApplicationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final ErrorCode errorCode;

  protected ApplicationException(ErrorCode errorCode, String clientSafeMessage) {
    super(clientSafeMessage);
    this.errorCode = errorCode;
  }

  public ErrorCode errorCode() {
    return errorCode;
  }

  /** Extra fields of the response, for facts a client needs besides the message. */
  public Map<String, Object> problemProperties() {
    return Map.of();
  }
}
