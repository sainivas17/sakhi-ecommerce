package com.sareestore.product.api;

import com.sareestore.media.domain.ImageDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

/** A photo of a colour as admins see it. The size is in pixels, as the photo is displayed. */
public record ImageResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String url,
    @Schema(requiredMode = RequiredMode.REQUIRED) int width,
    @Schema(requiredMode = RequiredMode.REQUIRED) int height,
    @Schema(description = "Empty when not written yet", requiredMode = RequiredMode.REQUIRED)
        String altText,
    @Schema(requiredMode = RequiredMode.REQUIRED) boolean isPrimary) {

  static ImageResponse from(ImageDetails image) {
    return new ImageResponse(
        image.id(), image.url(), image.width(), image.height(), image.altText(), image.primary());
  }
}
