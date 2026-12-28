package com.sareestore.common.error;

/**
 * A request field that breaks a rule only the domain can check. Reported like any other validation
 * failure, with the field named in {@code errors} (SPEC §7.1).
 */
public class InvalidFieldException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private final String field;

  public InvalidFieldException(String field, String clientSafeMessage) {
    super(ErrorCode.VALIDATION_FAILED, clientSafeMessage);
    this.field = field;
  }

  public FieldViolation violation() {
    return new FieldViolation(field, getMessage());
  }
}
