package com.sareestore.product.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sareestore.product.domain.Availability;
import com.sareestore.product.domain.CurrentPrice;
import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.StorefrontSaree;
import com.sareestore.taxonomy.domain.TermReference;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Everything shoppers see about one saree. Money is in paise. Never holds piece counts. */
public record StorefrontDetail(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String code,
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String description,
    @Schema(requiredMode = RequiredMode.REQUIRED) StorefrontTerm category,
    @Schema(description = "Left out when unknown", requiredMode = RequiredMode.NOT_REQUIRED)
        @JsonInclude(JsonInclude.Include.NON_NULL)
        StorefrontTerm fabric,
    @Schema(description = "In the owner's order", requiredMode = RequiredMode.REQUIRED)
        List<StorefrontTerm> occasions,
    @Schema(
            description = "Lowest current price of the colours that are not sold out",
            requiredMode = RequiredMode.REQUIRED)
        long minPricePaise,
    @Schema(requiredMode = RequiredMode.REQUIRED) long maxPricePaise,
    @Schema(requiredMode = RequiredMode.REQUIRED) Availability availability,
    @Schema(description = "In display order", requiredMode = RequiredMode.REQUIRED)
        List<DetailVariant> variants,
    @Schema(requiredMode = RequiredMode.REQUIRED) StorefrontSummary.DisplayVariant displayVariant,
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
        String careInstructions,
    @Schema(requiredMode = RequiredMode.REQUIRED) Instant publishedAt) {

  private static final Comparator<TermReference> OWNERS_ORDER =
      Comparator.comparingInt(TermReference::sortOrder).thenComparing(TermReference::name);

  static StorefrontDetail from(StorefrontSaree saree) {
    Product product = saree.product();
    TermReference care = saree.term(product.careId());
    return new StorefrontDetail(
        product.id(),
        product.code(),
        product.slug(),
        product.name(),
        product.description(),
        StorefrontTerm.from(saree.term(product.categoryId())),
        StorefrontTerm.from(saree.term(product.fabricId())),
        product.occasionIds().stream()
            .map(saree::term)
            .sorted(OWNERS_ORDER)
            .map(StorefrontTerm::from)
            .toList(),
        saree.minPricePaise(),
        saree.maxPricePaise(),
        saree.availability(),
        saree.variants().stream().map(variant -> DetailVariant.from(variant, saree)).toList(),
        StorefrontSummary.DisplayVariant.from(saree),
        product.lengthMeters(),
        product.hasBlousePiece(),
        product.blouseLengthMeters(),
        care == null ? null : care.name(),
        product.publishedAt());
  }

  /** One colour version with its own price and photos. */
  public record DetailVariant(
      @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = RequiredMode.REQUIRED) String code,
      @Schema(requiredMode = RequiredMode.REQUIRED) String colourKey,
      @Schema(description = "Main colour first", requiredMode = RequiredMode.REQUIRED)
          List<StorefrontColour> colours,
      @Schema(requiredMode = RequiredMode.REQUIRED) long mrpPaise,
      @Schema(requiredMode = RequiredMode.REQUIRED) long effectivePricePaise,
      @Schema(
              description = "Whole percent off the MRP, 0 without a running sale",
              requiredMode = RequiredMode.REQUIRED)
          int discountPercent,
      @Schema(
              description = "Only while the sale runs",
              types = {"string", "null"},
              requiredMode = RequiredMode.REQUIRED)
          String saleLabel,
      @Schema(requiredMode = RequiredMode.REQUIRED) Availability availability,
      @Schema(description = "The primary one first", requiredMode = RequiredMode.REQUIRED)
          List<StorefrontImage> images) {

    static DetailVariant from(ProductVariant variant, StorefrontSaree saree) {
      CurrentPrice price = saree.priceOf(variant);
      return new DetailVariant(
          variant.id(),
          variant.code(),
          variant.colourKey(),
          StorefrontColour.of(variant, saree),
          price.mrpPaise(),
          price.effectivePricePaise(),
          price.discountPercent(),
          StorefrontSummary.saleLabel(price, saree),
          variant.availability(),
          saree.photosOf(variant).stream().map(StorefrontImage::from).toList());
    }
  }
}
