package com.sareestore.product.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;

/**
 * One colour of a variant.
 *
 * @param termId the colour in the list, which names, filters, keys and codes use
 * @param part where it is on the saree, or null
 * @param shadeHex the exact colour to draw, or null to draw the one in the list
 */
@Embeddable
public record VariantColour(
    UUID termId, @Enumerated(EnumType.STRING) ColourPart part, String shadeHex) {

  /** The colour to draw. */
  public String hexOr(String listColourHex) {
    return shadeHex == null ? listColourHex : shadeHex;
  }
}
