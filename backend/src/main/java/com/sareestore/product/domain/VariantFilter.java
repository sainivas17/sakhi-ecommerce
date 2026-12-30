package com.sareestore.product.domain;

import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The filters that one and the same variant must satisfy: colour, price and on-sale (SPEC §5.2).
 * Written twice, side by side: in SQL to find the products, and in Java to pick the variant shown.
 *
 * @param colourIds any of these; empty does not narrow
 * @param minPricePaise inclusive, or null
 * @param maxPricePaise inclusive, or null
 * @param now decides which sales are running
 */
record VariantFilter(
    Set<UUID> colourIds, Long minPricePaise, Long maxPricePaise, boolean onSale, Instant now) {

  VariantFilter {
    colourIds = Set.copyOf(colourIds);
  }

  static VariantFilter none(Instant now) {
    return new VariantFilter(Set.of(), null, null, false, now);
  }

  boolean matches(ProductVariant variant) {
    VariantPricing pricing = variant.pricing();
    long price = pricing.at(now).effectivePricePaise();
    return (colourIds.isEmpty() || !Collections.disjoint(colourIds, variant.colourIds()))
        && (minPricePaise == null || price >= minPricePaise)
        && (maxPricePaise == null || price <= maxPricePaise)
        && (!onSale || pricing.isOnSale(now));
  }

  /** The same rules as {@link #matches}, for {@code variant} in {@code query}. */
  Predicate matches(Root<ProductVariant> variant, AbstractQuery<?> query, CriteriaBuilder builder) {
    List<Predicate> predicates = new ArrayList<>();
    if (!colourIds.isEmpty()) {
      predicates.add(hasColour(variant, colourIds, query, builder));
    }
    if (minPricePaise != null) {
      predicates.add(builder.ge(effectivePrice(variant, builder), minPricePaise));
    }
    if (maxPricePaise != null) {
      predicates.add(builder.le(effectivePrice(variant, builder), maxPricePaise));
    }
    if (onSale) {
      predicates.add(isOnSale(variant, builder));
    }
    return builder.and(predicates.toArray(Predicate[]::new));
  }

  static Predicate hasColour(
      Root<ProductVariant> variant,
      Set<UUID> colourIds,
      AbstractQuery<?> query,
      CriteriaBuilder builder) {
    Subquery<Integer> colours = query.subquery(Integer.class);
    Path<UUID> colourId = colours.correlate(variant).join("colours").get("termId");
    return builder.exists(colours.select(builder.literal(1)).where(colourId.in(colourIds)));
  }

  /** {@link CurrentPrice#effectivePricePaise} in SQL. */
  Expression<Long> effectivePrice(Root<ProductVariant> variant, CriteriaBuilder builder) {
    Path<VariantPricing> pricing = variant.get("pricing");
    return builder
        .<Long>selectCase()
        .when(isOnSale(variant, builder), pricing.<Long>get("salePricePaise"))
        .otherwise(pricing.<Long>get("mrpPaise"));
  }

  /** {@link VariantPricing#isOnSale} in SQL. */
  private Predicate isOnSale(Root<ProductVariant> variant, CriteriaBuilder builder) {
    Path<VariantPricing> pricing = variant.get("pricing");
    Path<Instant> startsAt = pricing.get("saleStartsAt");
    Path<Instant> endsAt = pricing.get("saleEndsAt");
    return builder.and(
        builder.isNotNull(pricing.get("salePricePaise")),
        builder.or(builder.isNull(startsAt), builder.lessThanOrEqualTo(startsAt, now)),
        builder.or(builder.isNull(endsAt), builder.greaterThan(endsAt, now)));
  }
}
