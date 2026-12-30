package com.sareestore.product.api;

import com.sareestore.product.domain.VariantColours;
import com.sareestore.product.domain.VariantEdit;
import com.sareestore.product.domain.VariantPricing;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UpdateVariantRequest(
    @Schema(
            description =
                "Leave out to keep them. It replaces every part and shade. Once the saree was "
                    + "published, the terms and their order are fixed")
        @Size(min = VariantColours.MIN, max = VariantColours.MAX)
        List<@NotNull @Valid VariantColourRequest> colours,
    @Schema(description = "In paise") @NotNull @Positive Long mrpPaise,
    @Schema(description = "In paise, lower than the MRP. Without it there is no sale") @Positive
        Long salePricePaise,
    @Schema(description = "A term of type SALE_LABEL") UUID saleLabelId,
    @Schema(description = "Without it the sale has already started") Instant saleStartsAt,
    @Schema(description = "Without it the sale does not end") Instant saleEndsAt,
    @NotNull Boolean isActive,
    @Schema(description = "The version the edit started from") @NotNull @PositiveOrZero
        Long version) {

  VariantEdit toEdit() {
    return new VariantEdit(
        colours == null ? null : VariantColourRequest.toColours(colours),
        new VariantPricing(mrpPaise, salePricePaise, saleLabelId, saleStartsAt, saleEndsAt),
        isActive,
        version);
  }
}
