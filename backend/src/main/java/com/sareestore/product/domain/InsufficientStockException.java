package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** Fewer pieces would be left than are held for reservations. */
public class InsufficientStockException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public InsufficientStockException(int stockOnHand, int stockReserved) {
    super(
        ErrorCode.INSUFFICIENT_STOCK,
        "There are %d pieces and %d are held, so this many cannot be removed."
            .formatted(stockOnHand, stockReserved));
  }
}
