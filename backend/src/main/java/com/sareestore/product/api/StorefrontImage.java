package com.sareestore.product.api;

import com.sareestore.media.domain.ImageLabel;
import com.sareestore.media.domain.Photo;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** A photo of a variant. The size is in pixels. */
public record StorefrontImage(
    @Schema(requiredMode = RequiredMode.REQUIRED) String url,
    @Schema(requiredMode = RequiredMode.REQUIRED) int width,
    @Schema(requiredMode = RequiredMode.REQUIRED) int height,
    @Schema(requiredMode = RequiredMode.REQUIRED) String alt,
    @Schema(
            description = "What the photo shows",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        ImageLabel label) {

  static StorefrontImage from(Photo photo) {
    return new StorefrontImage(
        photo.url(), photo.width(), photo.height(), photo.altText(), photo.label());
  }
}
