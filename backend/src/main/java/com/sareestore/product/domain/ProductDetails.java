package com.sareestore.product.domain;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * The descriptive fields of a product. Category, fabric, occasions and care are ids of taxonomy
 * terms; {@code categoryId} may be null until the product is published.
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
    occasionIds = Set.copyOf(occasionIds);
  }
}
