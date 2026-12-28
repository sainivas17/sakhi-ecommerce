package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;

/**
 * A change to the pieces on hand.
 *
 * @param delta pieces added, or removed when negative
 * @param note may be null
 * @param expectedStockOnHand the count the admin saw, so that sending it twice changes stock once
 */
public record StockAdjustment(int delta, StockReason reason, String note, int expectedStockOnHand) {

  /** The most pieces one request can add or remove. Catches typing mistakes. */
  public static final int MAX_PIECES = 100_000;

  public static final int MAX_NOTE_LENGTH = 500;

  public StockAdjustment {
    if (delta == 0) {
      throw new InvalidFieldException("delta", "must not be zero");
    }
  }
}
