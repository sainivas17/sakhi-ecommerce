package com.sareestore.taxonomy.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

public class TermNotFoundException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public TermNotFoundException() {
    super(ErrorCode.NOT_FOUND, "This term does not exist.");
  }
}
