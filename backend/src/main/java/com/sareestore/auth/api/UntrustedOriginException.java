package com.sareestore.auth.api;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** A call that relies on the refresh cookie did not come from the admin app. */
public class UntrustedOriginException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public UntrustedOriginException() {
    super(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.defaultDetail());
  }
}
