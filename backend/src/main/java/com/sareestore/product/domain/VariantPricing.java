package com.sareestore.product.domain;

import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.UUID;

/**
 * Price and optional sale of one colour, in paise (SPEC §5.2). A null sale bound means the sale is
 * open-ended on that side. The sale label is the id of a taxonomy term.
 */
@Embeddable
public record VariantPricing(
    long mrpPaise,
    Long salePricePaise,
    UUID saleLabelId,
    Instant saleStartsAt,
    Instant saleEndsAt) {

  public static VariantPricing withoutSale(long mrpPaise) {
    return new VariantPricing(mrpPaise, null, null, null, null);
  }
}
