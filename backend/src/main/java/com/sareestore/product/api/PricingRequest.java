package com.sareestore.product.api;

import com.sareestore.product.domain.VariantPricing;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.UUID;

/** One price and sale for every colour of a saree. */
public record PricingRequest(
    @Schema(description = "In paise") @NotNull @Positive Long mrpPaise,
    @Schema(description = "In paise, lower than the MRP. Without it there is no sale") @Positive
        Long salePricePaise,
    @Schema(description = "A term of type SALE_LABEL") UUID saleLabelId,
    @Schema(description = "Without it the sale has already started") Instant saleStartsAt,
    @Schema(description = "Without it the sale does not end") Instant saleEndsAt) {

  VariantPricing toPricing() {
    return new VariantPricing(mrpPaise, salePricePaise, saleLabelId, saleStartsAt, saleEndsAt);
  }
}
