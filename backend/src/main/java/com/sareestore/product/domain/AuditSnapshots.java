package com.sareestore.product.domain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Products and variants as the audit log stores them. Empty fields are left out. */
final class AuditSnapshots {

  static final String PRODUCT = "PRODUCT";
  static final String VARIANT = "PRODUCT_VARIANT";

  private AuditSnapshots() {}

  static Map<String, Object> of(Product product) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("code", product.code());
    values.put("slug", product.slug());
    values.put("name", product.name());
    putText(values, "description", product.description());
    putText(values, "categoryId", product.categoryId());
    putText(values, "fabricId", product.fabricId());
    values.put("occasionIds", product.occasionIds().stream().map(UUID::toString).sorted().toList());
    putText(values, "lengthMeters", product.lengthMeters());
    values.put("hasBlousePiece", product.hasBlousePiece());
    putText(values, "careId", product.careId());
    putText(values, "internalNotes", product.internalNotes());
    values.put("isFeatured", product.isFeatured());
    values.put("visibility", product.visibility().name());
    return values;
  }

  static Map<String, Object> of(ProductVariant variant) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("productId", variant.product().id().toString());
    values.put("code", variant.code());
    values.put("colourKey", variant.colourKey());
    values.put("colourIds", ids(variant.colourIds()));
    values.putAll(of(variant.pricing()));
    values.put("isActive", variant.isActive());
    values.put("sortOrder", variant.sortOrder());
    return values;
  }

  static Map<String, Object> of(VariantPricing pricing) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("mrpPaise", pricing.mrpPaise());
    if (pricing.salePricePaise() != null) {
      values.put("salePricePaise", pricing.salePricePaise());
    }
    putText(values, "saleLabelId", pricing.saleLabelId());
    putText(values, "saleStartsAt", pricing.saleStartsAt());
    putText(values, "saleEndsAt", pricing.saleEndsAt());
    return values;
  }

  static Map<String, Object> stockOf(int stockOnHand) {
    return Map.of("stockOnHand", stockOnHand);
  }

  /** The new count and what the admin said about it. */
  static Map<String, Object> adjusted(int stockOnHand, StockAdjustment adjustment) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("stockOnHand", stockOnHand);
    values.put("delta", adjustment.delta());
    values.put("reason", adjustment.reason().name());
    putText(values, "note", adjustment.note());
    return values;
  }

  /** A variant with its pieces on hand, for when it is added or deleted. */
  static Map<String, Object> withStock(ProductVariant variant) {
    Map<String, Object> values = of(variant);
    values.putAll(stockOf(variant.stockOnHand()));
    return values;
  }

  /** The price of every variant, by variant code. */
  static Map<String, Object> pricesOf(Collection<ProductVariant> variants) {
    Map<String, Object> values = new LinkedHashMap<>();
    variants.forEach(variant -> values.put(variant.code(), of(variant.pricing())));
    return values;
  }

  static Map<String, Object> orderOf(List<UUID> variantIds) {
    return Map.of("variantIds", ids(variantIds));
  }

  private static List<String> ids(List<UUID> ids) {
    return ids.stream().map(UUID::toString).toList();
  }

  private static void putText(Map<String, Object> values, String key, Object value) {
    if (value != null) {
      values.put(key, value.toString());
    }
  }
}
