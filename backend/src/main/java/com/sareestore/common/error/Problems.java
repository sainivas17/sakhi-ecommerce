package com.sareestore.common.error;

import java.util.List;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Builds the Problem Details bodies used by {@link GlobalExceptionHandler} and {@link
 * ProblemErrorController}, so every error response has the same shape (SPEC §7.1).
 */
final class Problems {

  static final String CODE_PROPERTY = "code";
  static final String ERRORS_PROPERTY = "errors";

  private Problems() {}

  /** A problem with the code's fixed detail and the given status. */
  static ProblemDetail of(HttpStatusCode status, ErrorCode code) {
    return of(status, code, code.defaultDetail());
  }

  static ProblemDetail of(HttpStatusCode status, ErrorCode code, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty(CODE_PROPERTY, code.name());
    if (code == ErrorCode.VALIDATION_FAILED) {
      problem.setProperty(ERRORS_PROPERTY, List.of());
    }
    return problem;
  }

  /** A framework error: code chosen from the status, fixed detail. */
  static ProblemDetail forFrameworkStatus(HttpStatusCode status) {
    return of(status, ErrorCode.forFrameworkStatus(status));
  }

  static ProblemDetail validationFailed(List<FieldViolation> violations) {
    ErrorCode code = ErrorCode.VALIDATION_FAILED;
    ProblemDetail problem = of(code.status(), code);
    problem.setProperty(ERRORS_PROPERTY, violations);
    return problem;
  }
}
