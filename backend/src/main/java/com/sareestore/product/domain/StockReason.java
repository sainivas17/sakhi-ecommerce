package com.sareestore.product.domain;

/** Why an admin changed the number of pieces. Sales are not adjustments. */
public enum StockReason {
  NEW_STOCK,
  COUNT_CORRECTION,
  DAMAGED,
  RETURNED
}
