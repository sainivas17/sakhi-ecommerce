package com.sareestore.auth.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** Sign-in failed. Deliberately does not say why, so it never reveals which emails exist. */
public class InvalidCredentialsException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public InvalidCredentialsException() {
    super(ErrorCode.UNAUTHENTICATED, "The email or password is incorrect.");
  }
}
