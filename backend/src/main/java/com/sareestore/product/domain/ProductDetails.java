package com.sareestore.product.domain;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * The descriptive fields of a product. Category, fabric and occasions are ids of taxonomy terms;
 * {@code categoryId} may be null until the product is published.
 */
public record ProductDetails(
    String name,
    String description,
    UUID categoryId,
    UUID fabricId,
    Set<UUID> occasionIds,
    BigDecimal lengthMeters,
    boolean hasBlousePiece,
    String careInstructions,
    String internalNotes,
    boolean featured) {

  public ProductDetails {
    occasionIds = Set.copyOf(occasionIds);
  }
}
