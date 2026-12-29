package com.sareestore.product.api;

import com.sareestore.product.domain.ProductSort;

/**
 * The values of the {@code sort} query parameter. Checked as text, because Spring would also accept
 * the names of the Java constants for an enum.
 */
final class SortParameter {

  static final String NEWEST = "newest";
  static final String PRICE_ASC = "priceAsc";
  static final String PRICE_DESC = "priceDesc";

  static final String PATTERN = NEWEST + "|" + PRICE_ASC + "|" + PRICE_DESC;
  static final String MESSAGE = "must be " + NEWEST + ", " + PRICE_ASC + " or " + PRICE_DESC;

  private SortParameter() {}

  /** For a value that matches {@link #PATTERN}. */
  static ProductSort toSort(String value) {
    return switch (value) {
      case NEWEST -> ProductSort.NEWEST;
      case PRICE_ASC -> ProductSort.PRICE_ASC;
      case PRICE_DESC -> ProductSort.PRICE_DESC;
      default -> throw new IllegalArgumentException("Unknown sort");
    };
  }
}
