package com.sareestore.product.api;

import com.sareestore.product.domain.ColourPart;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.StorefrontSaree;
import com.sareestore.product.domain.VariantColour;
import com.sareestore.taxonomy.domain.TermReference;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;

/** One colour of a variant. */
public record StorefrontColour(
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(
            description = "#RRGGBB. The exact shade, or else the colour of the list",
            requiredMode = RequiredMode.REQUIRED)
        String hex,
    @Schema(
            description = "Where the colour is on the saree",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        ColourPart part) {

  /** Main colour first. */
  static List<StorefrontColour> of(ProductVariant variant, StorefrontSaree saree) {
    return variant.colours().stream()
        .map(colour -> from(colour, saree.term(colour.termId())))
        .toList();
  }

  private static StorefrontColour from(VariantColour colour, TermReference term) {
    return new StorefrontColour(
        term.slug(), term.name(), colour.hexOr(term.colourHex()), colour.part());
  }
}
