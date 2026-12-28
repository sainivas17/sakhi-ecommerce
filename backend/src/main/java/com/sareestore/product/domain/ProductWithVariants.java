package com.sareestore.product.domain;

import java.util.List;
import java.util.UUID;

/** A product and all its variants in display order, with their colours and occasions loaded. */
public record ProductWithVariants(Product product, List<ProductVariant> variants) {

  public ProductWithVariants {
    variants = List.copyOf(variants);
  }

  /**
   * @throws VariantNotFoundException if the product has no such variant
   */
  ProductVariant variant(UUID variantId) {
    return variants.stream()
        .filter(variant -> variant.id().equals(variantId))
        .findFirst()
        .orElseThrow(VariantNotFoundException::new);
  }
}
