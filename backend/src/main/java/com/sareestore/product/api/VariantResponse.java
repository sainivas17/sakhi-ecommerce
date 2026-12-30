package com.sareestore.product.api;

import com.sareestore.media.domain.ImageDetails;
import com.sareestore.product.domain.Availability;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.VariantPricing;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One colour version of a saree as admins see it. Money is in paise. */
public record VariantResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String code,
    @Schema(requiredMode = RequiredMode.REQUIRED) String colourKey,
    @Schema(description = "Main colour first", requiredMode = RequiredMode.REQUIRED)
        List<VariantColourResponse> colours,
    @Schema(requiredMode = RequiredMode.REQUIRED) long mrpPaise,
    @Schema(
            types = {"integer", "null"},
            requiredMode = RequiredMode.REQUIRED)
        Long salePricePaise,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        UUID saleLabelId,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        Instant saleStartsAt,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        Instant saleEndsAt,
    @Schema(requiredMode = RequiredMode.REQUIRED) int stockOnHand,
    @Schema(requiredMode = RequiredMode.REQUIRED) int stockReserved,
    @Schema(description = "On hand and not held", requiredMode = RequiredMode.REQUIRED)
        int stockFree,
    @Schema(requiredMode = RequiredMode.REQUIRED) Availability availability,
    @Schema(requiredMode = RequiredMode.REQUIRED) boolean isActive,
    @Schema(requiredMode = RequiredMode.REQUIRED) int sortOrder,
    @Schema(description = "The primary one first", requiredMode = RequiredMode.REQUIRED)
        List<ImageResponse> images,
    @Schema(requiredMode = RequiredMode.REQUIRED) long version) {

  static VariantResponse from(ProductVariant variant, List<ImageDetails> images) {
    VariantPricing pricing = variant.pricing();
    return new VariantResponse(
        variant.id(),
        variant.code(),
        variant.colourKey(),
        variant.colours().stream().map(VariantColourResponse::from).toList(),
        pricing.mrpPaise(),
        pricing.salePricePaise(),
        pricing.saleLabelId(),
        pricing.saleStartsAt(),
        pricing.saleEndsAt(),
        variant.stockOnHand(),
        variant.stockReserved(),
        variant.stockFree(),
        variant.availability(),
        variant.isActive(),
        variant.sortOrder(),
        images.stream().map(ImageResponse::from).toList(),
        variant.version());
  }
}
