package com.sareestore.product.api;

import com.sareestore.media.domain.ImageDetails;
import com.sareestore.product.domain.Availability;
import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductWithVariants;
import com.sareestore.product.domain.Visibility;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A saree and its colours as admins see them. */
public record ProductResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String code,
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String description,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        UUID categoryId,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        UUID fabricId,
    @Schema(requiredMode = RequiredMode.REQUIRED) Set<UUID> occasionIds,
    @Schema(
            types = {"number", "null"},
            requiredMode = RequiredMode.REQUIRED)
        BigDecimal lengthMeters,
    @Schema(requiredMode = RequiredMode.REQUIRED) boolean hasBlousePiece,
    @Schema(
            types = {"number", "null"},
            requiredMode = RequiredMode.REQUIRED)
        BigDecimal blouseLengthMeters,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        UUID careId,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String internalNotes,
    @Schema(requiredMode = RequiredMode.REQUIRED) boolean isFeatured,
    @Schema(requiredMode = RequiredMode.REQUIRED) Visibility visibility,
    @Schema(
            description = "Over the colours that are turned on",
            requiredMode = RequiredMode.REQUIRED)
        Availability availability,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        Instant publishedAt,
    @Schema(
            description = "Null while there is stock",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        Instant soldOutAt,
    @Schema(description = "In display order", requiredMode = RequiredMode.REQUIRED)
        List<VariantResponse> variants,
    @Schema(requiredMode = RequiredMode.REQUIRED) long version) {

  static ProductResponse from(ProductWithVariants saree, Map<UUID, List<ImageDetails>> images) {
    Product product = saree.product();
    return new ProductResponse(
        product.id(),
        product.code(),
        product.slug(),
        product.name(),
        product.description(),
        product.categoryId(),
        product.fabricId(),
        product.occasionIds(),
        product.lengthMeters(),
        product.hasBlousePiece(),
        product.blouseLengthMeters(),
        product.careId(),
        product.internalNotes(),
        product.isFeatured(),
        product.visibility(),
        saree.availability(),
        product.publishedAt(),
        product.soldOutAt(),
        saree.variants().stream()
            .map(variant ->
                VariantResponse.from(variant, images.getOrDefault(variant.id(), List.of())))
            .toList(),
        product.version());
  }
}
