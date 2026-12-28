package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** A variant with held pieces cannot be turned off or deleted. */
public class PiecesHeldException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public PiecesHeldException() {
    super(
        ErrorCode.CONFLICT,
        "Pieces of this colour are held for reservations. Complete or cancel those first.");
  }
}
