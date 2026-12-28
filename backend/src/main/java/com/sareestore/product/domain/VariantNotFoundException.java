package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** No variant has the id. */
public class VariantNotFoundException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public VariantNotFoundException() {
    super(ErrorCode.NOT_FOUND, "This colour does not exist.");
  }
}
