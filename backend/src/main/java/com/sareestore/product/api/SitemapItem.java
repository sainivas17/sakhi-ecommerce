package com.sareestore.product.api;

import com.sareestore.product.domain.SitemapEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;

/** The page of one saree. */
public record SitemapItem(
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt) {

  static SitemapItem from(SitemapEntry entry) {
    return new SitemapItem(entry.slug(), entry.updatedAt());
  }
}
