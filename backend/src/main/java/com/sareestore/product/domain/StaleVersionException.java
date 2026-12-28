package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The admin edited an older copy than the one stored now. */
public class StaleVersionException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public StaleVersionException() {
    super(
        ErrorCode.CONFLICT,
        "Someone else changed this while you were editing. Reload it and try again.");
  }
}
