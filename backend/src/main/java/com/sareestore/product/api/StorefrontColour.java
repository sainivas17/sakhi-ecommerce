package com.sareestore.product.api;

import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.StorefrontSaree;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;

/** One colour of a variant. */
public record StorefrontColour(
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(description = "#RRGGBB", requiredMode = RequiredMode.REQUIRED) String hex) {

  /** Main colour first. */
  static List<StorefrontColour> of(ProductVariant variant, StorefrontSaree saree) {
    return variant.colourIds().stream()
        .map(saree::term)
        .map(colour -> new StorefrontColour(colour.slug(), colour.name(), colour.colourHex()))
        .toList();
  }
}
