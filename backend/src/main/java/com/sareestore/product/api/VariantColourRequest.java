package com.sareestore.product.api;

import com.sareestore.common.validation.ColourHex;
import com.sareestore.product.domain.ColourPart;
import com.sareestore.product.domain.VariantColour;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;

/** One chosen colour of a variant. */
public record VariantColourRequest(
    @Schema(description = "A term of type COLOUR") @NotNull UUID termId,
    @Schema(description = "Where the colour is on the saree") ColourPart part,
    @Schema(description = "#RRGGBB. Without it the colour of the list is drawn")
        @Pattern(regexp = ColourHex.PATTERN, message = ColourHex.MESSAGE)
        String shadeHex) {

  static List<VariantColour> toColours(List<VariantColourRequest> requests) {
    return requests.stream()
        .map(request -> new VariantColour(request.termId, request.part, request.shadeHex))
        .toList();
  }
}
