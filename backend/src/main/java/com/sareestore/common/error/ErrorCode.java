package com.sareestore.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Stable, upper snake case error codes sent in the {@code code} field of every Problem Details
 * response (SPEC §7.1). Features add their own codes here as they are built.
 *
 * <p>Each code has a status, used when an {@link ApplicationException} carries it, and a fixed,
 * client-safe {@code detail}, used for framework errors so request data is never echoed back.
 */
public enum ErrorCode {
  VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "The request is not valid."),
  UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentication is required."),
  FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to do this."),
  NOT_FOUND(HttpStatus.NOT_FOUND, "The requested resource was not found."),
  CONFLICT(HttpStatus.CONFLICT, "The request conflicts with the current state of the resource."),
  INSUFFICIENT_STOCK(HttpStatus.CONFLICT, "There are not enough free pieces."),
  PRODUCT_NOT_PUBLISHABLE(HttpStatus.CONFLICT, "The product is missing something it needs."),
  RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Please try again later."),
  STORAGE_UNAVAILABLE(
      HttpStatus.SERVICE_UNAVAILABLE, "Photos cannot be saved right now. Please try again."),
  /**
   * A request the API does not support: wrong method (405), unacceptable response type (406),
   * unsupported media type (415) and similar. Framework responses keep their own status.
   */
  REQUEST_NOT_SUPPORTED(HttpStatus.METHOD_NOT_ALLOWED, "This request is not supported."),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");

  private final HttpStatus status;
  private final String defaultDetail;

  ErrorCode(HttpStatus status, String defaultDetail) {
    this.status = status;
    this.defaultDetail = defaultDetail;
  }

  public HttpStatus status() {
    return status;
  }

  public String defaultDetail() {
    return defaultDetail;
  }

  /** The code for an error status produced by the framework rather than by our code. */
  public static ErrorCode forFrameworkStatus(HttpStatusCode status) {
    if (status.is5xxServerError()) {
      return INTERNAL_ERROR;
    }
    HttpStatus known = HttpStatus.resolve(status.value());
    if (known == null) {
      return REQUEST_NOT_SUPPORTED;
    }
    return switch (known) {
      case BAD_REQUEST -> VALIDATION_FAILED;
      case UNAUTHORIZED -> UNAUTHENTICATED;
      case FORBIDDEN -> FORBIDDEN;
      case NOT_FOUND -> NOT_FOUND;
      case CONFLICT -> CONFLICT;
      case TOO_MANY_REQUESTS -> RATE_LIMITED;
      default -> REQUEST_NOT_SUPPORTED;
    };
  }
}
