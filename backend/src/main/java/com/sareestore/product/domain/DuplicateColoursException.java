package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The product already has a variant with the same colours in the same order. */
public class DuplicateColoursException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public DuplicateColoursException(String existingCode) {
    super(
        ErrorCode.CONFLICT,
        "%s already has these colours in this order. Change its quantity instead."
            .formatted(existingCode));
  }
}
