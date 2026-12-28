package com.sareestore.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;
import java.util.UUID;
import org.springframework.util.StringUtils;

/**
 * The descriptive fields of a product. Category, fabric, occasions and care are ids of taxonomy
 * terms; {@code categoryId} may be null until the product is published. Outer spaces are removed,
 * and blank text becomes null.
 */
public record ProductDetails(
    String name,
    String description,
    UUID categoryId,
    UUID fabricId,
    Set<UUID> occasionIds,
    BigDecimal lengthMeters,
    boolean hasBlousePiece,
    UUID careId,
    String internalNotes,
    boolean featured) {

  public ProductDetails {
    name = name.strip();
    description = textOrNull(description);
    internalNotes = textOrNull(internalNotes);
    occasionIds = Set.copyOf(occasionIds);
    if (lengthMeters != null) {
      lengthMeters = lengthMeters.setScale(Product.LENGTH_DECIMALS, RoundingMode.HALF_UP);
    }
  }

  private static String textOrNull(String text) {
    return StringUtils.hasText(text) ? text.strip() : null;
  }
}
