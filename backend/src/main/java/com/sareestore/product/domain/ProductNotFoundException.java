package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** No product has the id. */
public class ProductNotFoundException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public ProductNotFoundException() {
    super(ErrorCode.NOT_FOUND, "This saree does not exist.");
  }
}
