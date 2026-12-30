package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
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
    BigDecimal blouseLengthMeters,
    UUID careId,
    String internalNotes,
    boolean featured) {

  public ProductDetails {
    name = name.strip();
    description = textOrNull(description);
    internalNotes = textOrNull(internalNotes);
    occasionIds = Set.copyOf(occasionIds);
    lengthMeters = atStoredScale(lengthMeters);
    blouseLengthMeters = atStoredScale(blouseLengthMeters);
  }

  /**
   * @throws InvalidFieldException if there is a blouse length without a blouse piece
   */
  void requireValid() {
    if (blouseLengthMeters != null && !hasBlousePiece) {
      throw new InvalidFieldException("blouseLengthMeters", "is only allowed with a blouse piece");
    }
  }

  private static BigDecimal atStoredScale(BigDecimal length) {
    return length == null ? null : length.setScale(Product.LENGTH_DECIMALS, RoundingMode.HALF_UP);
  }

  private static String textOrNull(String text) {
    return StringUtils.hasText(text) ? text.strip() : null;
  }
}
