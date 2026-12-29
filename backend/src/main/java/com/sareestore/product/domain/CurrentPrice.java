package com.sareestore.product.domain;

import java.util.UUID;

/**
 * What a variant costs at one moment, in paise (SPEC §5.2).
 *
 * @param discountPercent whole percent off the MRP, rounded down; 0 without a sale
 * @param saleLabelId null without a sale, or when the sale has no label
 */
public record CurrentPrice(
    long mrpPaise, long effectivePricePaise, int discountPercent, UUID saleLabelId) {

  private static final int PERCENT = 100;

  static CurrentPrice withoutSale(long mrpPaise) {
    return new CurrentPrice(mrpPaise, mrpPaise, 0, null);
  }

  static CurrentPrice onSale(long mrpPaise, long salePricePaise, UUID saleLabelId) {
    // Rounded down, so the saving is never overstated.
    int discountPercent =
        Math.toIntExact(Math.multiplyExact(mrpPaise - salePricePaise, PERCENT) / mrpPaise);
    return new CurrentPrice(mrpPaise, salePricePaise, discountPercent, saleLabelId);
  }
}
