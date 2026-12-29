package com.sareestore.product.api;

import com.sareestore.product.domain.StorefrontSaree;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;

/** A short list of sarees that is never split into pages. */
public record StorefrontItems(
    @Schema(requiredMode = RequiredMode.REQUIRED) List<StorefrontSummary> items) {

  public StorefrontItems {
    items = List.copyOf(items);
  }

  static StorefrontItems from(List<StorefrontSaree> sarees) {
    return new StorefrontItems(sarees.stream().map(StorefrontSummary::from).toList());
  }
}
