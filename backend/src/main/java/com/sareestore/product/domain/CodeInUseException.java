package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** Another product or variant already has the code or web address. */
public class CodeInUseException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private CodeInUseException(String clientSafeMessage) {
    super(ErrorCode.CONFLICT, clientSafeMessage);
  }

  static CodeInUseException of(String code) {
    return new CodeInUseException("The code %s is already in use.".formatted(code));
  }

  /** Someone else took it at the same moment. */
  static CodeInUseException takenMeanwhile() {
    return new CodeInUseException("This code was just taken by someone else. Try again.");
  }

  static CodeInUseException slug() {
    return new CodeInUseException(
        "Another saree already has the same web address. Change the name or the code.");
  }
}
