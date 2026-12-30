package com.sareestore.product.api;

import com.sareestore.product.domain.ColourPart;
import com.sareestore.product.domain.VariantColour;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

/** One colour of a variant as admins chose it. */
public record VariantColourResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID termId,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        ColourPart part,
    @Schema(
            description = "#RRGGBB, or null to draw the colour of the list",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String shadeHex) {

  static VariantColourResponse from(VariantColour colour) {
    return new VariantColourResponse(colour.termId(), colour.part(), colour.shadeHex());
  }
}
