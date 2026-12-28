package com.sareestore.product.domain;

import java.util.Collection;

/**
 * What shoppers can do with a variant or product. Derived from the stock counters, never stored.
 */
public enum Availability {
  /** At least one free piece. */
  AVAILABLE,
  /** Pieces on hand, but all are held for reservations. */
  RESERVED,
  /** No pieces on hand. */
  SOLD_OUT;

  static Availability ofPieces(int onHand, int reserved) {
    if (onHand == 0) {
      return SOLD_OUT;
    }
    return onHand > reserved ? AVAILABLE : RESERVED;
  }

  /** The best one among the active variants. Without any, there is nothing to sell. */
  static Availability ofProduct(Collection<ProductVariant> variants) {
    return variants.stream()
        .filter(ProductVariant::isActive)
        .map(ProductVariant::availability)
        .min(Enum::compareTo)
        .orElse(SOLD_OUT);
  }
}
