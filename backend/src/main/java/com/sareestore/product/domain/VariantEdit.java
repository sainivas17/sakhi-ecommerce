package com.sareestore.product.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What an admin may change about one variant. Null {@code newColourIds} keeps the colours. */
public record VariantEdit(
    List<UUID> newColourIds, VariantPricing pricing, boolean active, long version) {

  public VariantEdit {
    newColourIds = newColourIds == null ? null : List.copyOf(newColourIds);
  }

  Optional<List<UUID>> colourIds() {
    return Optional.ofNullable(newColourIds);
  }
}
