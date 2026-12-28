package com.sareestore.product.api;

import com.sareestore.product.domain.StockAdjustment;
import com.sareestore.product.domain.VariantColours;
import com.sareestore.product.domain.VariantPricing;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateVariantRequest(
    @Schema(description = "1 to 5 different terms of type COLOUR, main colour first")
        @NotNull
        @Size(min = VariantColours.MIN, max = VariantColours.MAX)
        List<@NotNull UUID> colourIds,
    @Schema(description = "Pieces on hand")
        @NotNull
        @PositiveOrZero
        @Max(StockAdjustment.MAX_PIECES)
        Integer initialQuantity,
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
