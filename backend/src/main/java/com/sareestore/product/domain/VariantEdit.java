package com.sareestore.product.domain;

import java.util.List;
import java.util.Optional;

/** What an admin may change about one variant. Null {@code newColours} keeps the colours. */
public record VariantEdit(
    List<VariantColour> newColours, VariantPricing pricing, boolean active, long version) {

  public VariantEdit {
    newColours = newColours == null ? null : List.copyOf(newColours);
  }

  Optional<List<VariantColour>> colours() {
    return Optional.ofNullable(newColours);
  }
}
