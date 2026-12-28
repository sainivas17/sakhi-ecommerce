package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** Codes and colours are quoted by customers once a product was published, so they stay. */
public class FixedAfterPublishException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private FixedAfterPublishException(String clientSafeMessage) {
    super(ErrorCode.CONFLICT, clientSafeMessage);
  }

  static FixedAfterPublishException productCode() {
    return new FixedAfterPublishException(
        "This saree has been published, so its code can no longer change.");
  }

  static FixedAfterPublishException variantColours() {
    return new FixedAfterPublishException(
        "This saree has been published, so the colours of a version can no longer change.");
  }
}
