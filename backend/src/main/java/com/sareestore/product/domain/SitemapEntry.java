package com.sareestore.product.domain;

import java.time.Instant;

/** A published product's page, and when the product or one of its active variants last changed. */
public record SitemapEntry(String slug, Instant updatedAt) {

  public SitemapEntry(String slug, Instant productUpdatedAt, Instant variantUpdatedAt) {
    this(slug, productUpdatedAt.isAfter(variantUpdatedAt) ? productUpdatedAt : variantUpdatedAt);
  }
}
