package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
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

  /**
   * Checked for new prices only, never when a stored one is loaded.
   *
   * @throws InvalidFieldException if the sale is not below the MRP or ends before it starts
   */
  void requireValid() {
    if (salePricePaise != null && salePricePaise >= mrpPaise) {
      throw new InvalidFieldException("salePricePaise", "must be lower than the MRP");
    }
    if (saleStartsAt != null && saleEndsAt != null && !saleEndsAt.isAfter(saleStartsAt)) {
      throw new InvalidFieldException("saleEndsAt", "must be after the start of the sale");
    }
  }
}
