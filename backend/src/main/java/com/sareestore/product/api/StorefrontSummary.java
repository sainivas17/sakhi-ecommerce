package com.sareestore.product.api;

import com.sareestore.product.domain.Availability;
import com.sareestore.product.domain.CurrentPrice;
import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.StorefrontSaree;
import com.sareestore.taxonomy.domain.TermReference;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

/** A saree in a list, as shoppers see it. Money is in paise. Never holds piece counts. */
public record StorefrontSummary(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) String code,
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(requiredMode = RequiredMode.REQUIRED) StorefrontTerm category,
    @Schema(
            description = "Lowest current price of the colours that are not sold out",
            requiredMode = RequiredMode.REQUIRED)
        long minPricePaise,
    @Schema(requiredMode = RequiredMode.REQUIRED) long maxPricePaise,
    @Schema(requiredMode = RequiredMode.REQUIRED) Availability availability,
    @Schema(description = "In display order", requiredMode = RequiredMode.REQUIRED)
        List<SummaryVariant> variants,
    @Schema(requiredMode = RequiredMode.REQUIRED) DisplayVariant displayVariant) {

  static StorefrontSummary from(StorefrontSaree saree) {
    Product product = saree.product();
    return new StorefrontSummary(
        product.id(),
        product.code(),
        product.slug(),
        product.name(),
        StorefrontTerm.from(saree.term(product.categoryId())),
        saree.minPricePaise(),
        saree.maxPricePaise(),
        saree.availability(),
        saree.variants().stream().map(variant -> SummaryVariant.from(variant, saree)).toList(),
        DisplayVariant.from(saree));
  }

  /** The text of a sale label, or null without one. */
  static String saleLabel(CurrentPrice price, StorefrontSaree saree) {
    TermReference label = saree.term(price.saleLabelId());
    return label == null ? null : label.name();
  }

  /** One colour version, for its swatch. */
  public record SummaryVariant(
      @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = RequiredMode.REQUIRED) String colourKey,
      @Schema(description = "Main colour first", requiredMode = RequiredMode.REQUIRED)
          List<StorefrontColour> colours,
      @Schema(requiredMode = RequiredMode.REQUIRED) Availability availability) {

    static SummaryVariant from(ProductVariant variant, StorefrontSaree saree) {
      return new SummaryVariant(
          variant.id(),
          variant.colourKey(),
          StorefrontColour.of(variant, saree),
          variant.availability());
    }
  }

  /** The colour version whose photo and price the list shows. */
  public record DisplayVariant(
      @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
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
      @Schema(requiredMode = RequiredMode.REQUIRED) StorefrontImage primaryImage) {

    static DisplayVariant from(StorefrontSaree saree) {
      ProductVariant variant = saree.displayVariant();
      CurrentPrice price = saree.priceOf(variant);
      return new DisplayVariant(
          variant.id(),
          variant.colourKey(),
          StorefrontColour.of(variant, saree),
          price.mrpPaise(),
          price.effectivePricePaise(),
          price.discountPercent(),
          StorefrontSummary.saleLabel(price, saree),
          // An active variant of a published saree always has a photo (SPEC §5.1).
          StorefrontImage.from(saree.photosOf(variant).getFirst()));
    }
  }
}
