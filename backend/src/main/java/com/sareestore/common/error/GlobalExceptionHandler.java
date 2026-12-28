package com.sareestore.common.error;

import com.sareestore.common.ratelimit.RateLimitExceededException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * The single place where exceptions become HTTP responses: RFC 9457 Problem Details with a stable
 * {@code code} and, for validation failures, an {@code errors} list (SPEC §7.1, STANDARDS §2.3).
 * Errors raised outside Spring MVC reach {@link ProblemErrorController} instead, which uses the
 * same {@link Problems} factory.
 *
 * <p>Framework errors (bad JSON, unknown route, wrong method) keep the status Spring chose and get
 * a fixed detail. Only an {@link ApplicationException}'s message, written to be client safe,
 * reaches the client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  static final String REQUIRED_MESSAGE = "is required";
  static final String WRONG_TYPE_MESSAGE = "has the wrong type";

  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(ApplicationException.class)
  ResponseEntity<ProblemDetail> handleApplicationException(ApplicationException exception) {
    ErrorCode code = exception.errorCode();
    ProblemDetail problem = Problems.of(code.status(), code, exception.getMessage());
    exception.problemProperties().forEach(problem::setProperty);
    return respond(problem);
  }

  @ExceptionHandler(InvalidFieldException.class)
  ResponseEntity<ProblemDetail> handleInvalidField(InvalidFieldException exception) {
    return respond(Problems.validationFailed(List.of(exception.violation())));
  }

  @ExceptionHandler(RateLimitExceededException.class)
  ResponseEntity<ProblemDetail> handleRateLimitExceeded(RateLimitExceededException exception) {
    ErrorCode code = exception.errorCode();
    return ResponseEntity.status(code.status())
        .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.retryAfterSeconds()))
        .body(Problems.of(code.status(), code));
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<ProblemDetail> handleAuthenticationException() {
    ErrorCode code = ErrorCode.UNAUTHENTICATED;
    return respond(Problems.of(code.status(), code));
  }

  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<ProblemDetail> handleAccessDeniedException() {
    ErrorCode code = ErrorCode.FORBIDDEN;
    return respond(Problems.of(code.status(), code));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ProblemDetail> handleUnexpectedException(Exception exception) {
    LOG.error("Unhandled exception", exception);
    ErrorCode code = ErrorCode.INTERNAL_ERROR;
    return respond(Problems.of(code.status(), code));
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldViolation> violations =
        exception.getBindingResult().getAllErrors().stream()
            .map(GlobalExceptionHandler::toViolation)
            .toList();
    return validationFailed(violations, headers);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldViolation> violations =
        exception.getParameterValidationResults().stream()
            .flatMap(result ->
                result.getResolvableErrors().stream()
                    .map(error ->
                        toViolation(error, result.getMethodParameter().getParameterName())))
            .toList();
    return validationFailed(violations, headers);
  }

  @Override
  protected ResponseEntity<Object> handleMissingServletRequestParameter(
      MissingServletRequestParameterException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    FieldViolation violation = new FieldViolation(exception.getParameterName(), REQUIRED_MESSAGE);
    return validationFailed(List.of(violation), headers);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      TypeMismatchException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    FieldViolation violation = new FieldViolation(exception.getPropertyName(), WRONG_TYPE_MESSAGE);
    return validationFailed(List.of(violation), headers);
  }

  /** Every other framework error: keep Spring's status, replace its detail with a fixed one. */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception exception,
      Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    return ResponseEntity.status(statusCode)
        .headers(headers)
        .body(Problems.forFrameworkStatus(statusCode));
  }

  private static ResponseEntity<Object> validationFailed(
      List<FieldViolation> violations, HttpHeaders headers) {
    ProblemDetail problem = Problems.validationFailed(violations);
    return ResponseEntity.status(problem.getStatus()).headers(headers).body(problem);
  }

  private static FieldViolation toViolation(ObjectError error) {
    return toViolation(error, error.getObjectName());
  }

  private static FieldViolation toViolation(MessageSourceResolvable error, String fallbackField) {
    String field = error instanceof FieldError fieldError ? fieldError.getField() : fallbackField;
    return new FieldViolation(field, error.getDefaultMessage());
  }

  private static ResponseEntity<ProblemDetail> respond(ProblemDetail problem) {
    return ResponseEntity.status(problem.getStatus()).body(problem);
  }
}
