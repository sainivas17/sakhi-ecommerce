package com.sareestore.product.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** The variants of a wishlist. */
public record LookupRequest(
    @NotNull @Size(max = LookupRequest.MAX_VARIANTS) List<@NotNull UUID> variantIds) {

  static final int MAX_VARIANTS = 50;
}
