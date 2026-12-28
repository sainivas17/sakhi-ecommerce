package com.sareestore.product.domain;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** A product and all its variants in display order, with their colours and occasions loaded. */
public record ProductWithVariants(Product product, List<ProductVariant> variants) {

  public ProductWithVariants {
    variants = List.copyOf(variants);
  }

  ProductWithVariants with(ProductVariant added) {
    return new ProductWithVariants(
        product, Stream.concat(variants.stream(), Stream.of(added)).toList());
  }

  ProductWithVariants without(ProductVariant removed) {
    return new ProductWithVariants(
        product, variants.stream().filter(variant -> !variant.id().equals(removed.id())).toList());
  }

  public Availability availability() {
    return Availability.ofProduct(variants);
  }

  /**
   * One of the variants.
   *
   * @throws VariantNotFoundException if the product has no such variant
   */
  ProductVariant variant(UUID variantId) {
    return variants.stream()
        .filter(variant -> variant.id().equals(variantId))
        .findFirst()
        .orElseThrow(VariantNotFoundException::new);
  }
}
