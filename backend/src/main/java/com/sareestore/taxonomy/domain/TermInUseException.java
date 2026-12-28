package com.sareestore.taxonomy.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

public class TermInUseException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public TermInUseException() {
    super(
        ErrorCode.CONFLICT, "Sarees use this term, so it cannot be deleted. Turn it off instead.");
  }
}
