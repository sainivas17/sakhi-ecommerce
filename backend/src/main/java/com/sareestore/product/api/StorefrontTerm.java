package com.sareestore.product.api;

import com.sareestore.taxonomy.domain.TermReference;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** A category, fabric or occasion of a saree. */
public record StorefrontTerm(
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name) {

  /** Null for null. */
  static StorefrontTerm from(TermReference term) {
    return term == null ? null : new StorefrontTerm(term.slug(), term.name());
  }
}
