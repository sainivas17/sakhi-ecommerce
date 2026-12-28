package com.sareestore.auth.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The refresh token is missing, unknown, expired or revoked, or its admin was deactivated. */
public class SessionEndedException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public SessionEndedException() {
    super(ErrorCode.UNAUTHENTICATED, "Your session has ended. Please sign in again.");
  }
}
