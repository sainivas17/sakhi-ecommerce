package com.sareestore.product.domain;

import com.sareestore.common.text.LikePatterns;
import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;

/**
 * The storefront's product queries (SPEC §5.2, §7.2). Only published products are found, and only
 * through variants that count: the active ones that are not sold out, or every active one when the
 * whole product is sold out. When a variant code was typed in full, that variant is the only one
 * the variant filter looks at, whatever its stock, because customers quote codes.
 *
 * @param categoryIds any of these; empty does not narrow, here and in the other sets
 * @param words each search word with the terms it is part of the name of; all words must match
 * @param soldOutAfter products that sold out at this time or earlier are left out
 */
record StorefrontCriteria(
    Set<UUID> categoryIds,
    Set<UUID> fabricIds,
    Set<UUID> occasionIds,
    boolean featured,
    Map<String, Set<UUID>> words,
    VariantFilter variantFilter,
    Instant soldOutAfter) {

  private static final String CATEGORY_ID = "categoryId";
  private static final String FABRIC_ID = "fabricId";
  private static final String SOLD_OUT_AT = "soldOutAt";
  private static final String STOCK_ON_HAND = "stockOnHand";

  StorefrontCriteria {
    categoryIds = Set.copyOf(categoryIds);
    fabricIds = Set.copyOf(fabricIds);
    occasionIds = Set.copyOf(occasionIds);
    words = Map.copyOf(words);
  }

  /** Every listed product of one category. */
  static StorefrontCriteria ofCategory(UUID categoryId, Instant now, Instant soldOutAfter) {
    return new StorefrontCriteria(
        Set.of(categoryId),
        Set.of(),
        Set.of(),
        false,
        Map.of(),
        VariantFilter.none(now),
        soldOutAfter);
  }

  /** The matching products. Each order ends with the id, so pages never repeat or skip one. */
  Specification<Product> sortedBy(ProductSort sort) {
    return (product, query, builder) -> {
      Order chosen =
          switch (sort) {
            case NEWEST -> builder.desc(product.get("publishedAt"));
            case PRICE_ASC -> builder.asc(lowestPrice(product, query, builder));
            case PRICE_DESC -> builder.desc(lowestPrice(product, query, builder));
          };
      query.orderBy(soldOutLast(product, builder), chosen, builder.desc(product.get("id")));
      return matches(product, query, builder);
    };
  }

  /** The matching products other than {@code productId}: available first, then nearest in price. */
  Specification<Product> nearestTo(UUID productId, long pricePaise) {
    return (product, query, builder) -> {
      Predicate anyFree =
          anyCountingVariant(
              product,
              query,
              builder,
              variant ->
                  builder.gt(
                      variant.<Integer>get(STOCK_ON_HAND), variant.<Integer>get("stockReserved")));
      Expression<Long> distance =
          builder.abs(builder.diff(lowestPrice(product, query, builder), pricePaise));
      query.orderBy(
          soldOutLast(product, builder),
          firstWhere(anyFree, builder),
          builder.asc(distance),
          builder.desc(product.get("id")));
      return builder.and(
          matches(product, query, builder), builder.notEqual(product.get("id"), productId));
    };
  }

  private static Order soldOutLast(Root<Product> product, CriteriaBuilder builder) {
    return firstWhere(builder.isNull(product.get(SOLD_OUT_AT)), builder);
  }

  private static Order firstWhere(Predicate condition, CriteriaBuilder builder) {
    return builder.asc(builder.<Integer>selectCase().when(condition, 0).otherwise(1));
  }

  private Predicate matches(
      Root<Product> product, CriteriaQuery<?> query, CriteriaBuilder builder) {
    List<Predicate> predicates = new ArrayList<>();
    predicates.add(builder.equal(product.get("visibility"), Visibility.PUBLISHED));
    predicates.add(
        builder.or(
            builder.isNull(product.get(SOLD_OUT_AT)),
            builder.greaterThan(product.<Instant>get(SOLD_OUT_AT), soldOutAfter)));
    predicates.add(
        anyVariant(
            query,
            builder,
            variant ->
                builder.and(
                    isCandidate(variant, product, query, builder),
                    variantFilter.matches(variant, query, builder))));
    if (!categoryIds.isEmpty()) {
      predicates.add(product.get(CATEGORY_ID).in(categoryIds));
    }
    if (!fabricIds.isEmpty()) {
      predicates.add(product.get(FABRIC_ID).in(fabricIds));
    }
    if (!occasionIds.isEmpty()) {
      predicates.add(hasOccasion(product, occasionIds, query, builder));
    }
    if (featured) {
      predicates.add(builder.isTrue(product.get("featured")));
    }
    words.forEach(
        (word, termIds) -> predicates.add(mentions(word, termIds, product, query, builder)));
    return builder.and(predicates.toArray(Predicate[]::new));
  }

  private static Predicate mentions(
      String word,
      Set<UUID> termIds,
      Root<Product> product,
      CriteriaQuery<?> query,
      CriteriaBuilder builder) {
    List<Predicate> places = new ArrayList<>();
    places.add(contains(product.get("name"), word, builder));
    places.add(contains(product.get("code"), word, builder));
    places.add(
        anyCountingVariant(
            product, query, builder, variant -> contains(variant.get("code"), word, builder)));
    places.add(
        anyVariant(query, builder, variant -> isQuoted(variant, product, Set.of(word), builder)));
    if (!termIds.isEmpty()) {
      places.add(product.get(CATEGORY_ID).in(termIds));
      places.add(product.get(FABRIC_ID).in(termIds));
      places.add(hasOccasion(product, termIds, query, builder));
      places.add(
          anyCountingVariant(
              product,
              query,
              builder,
              variant -> VariantFilter.hasColour(variant, termIds, query, builder)));
    }
    return builder.or(places.toArray(Predicate[]::new));
  }

  /** ILIKE rather than lower(...), because only that can use the trigram index. */
  private static Predicate contains(Path<String> text, String word, CriteriaBuilder builder) {
    return ((HibernateCriteriaBuilder) builder)
        .ilike(text, LikePatterns.containing(word), LikePatterns.ESCAPE);
  }

  private static Predicate hasOccasion(
      Root<Product> product, Set<UUID> termIds, CriteriaQuery<?> query, CriteriaBuilder builder) {
    Subquery<Integer> occasions = query.subquery(Integer.class);
    Path<UUID> occasionId = occasions.correlate(product).join("occasionIds");
    return builder.exists(occasions.select(builder.literal(1)).where(occasionId.in(termIds)));
  }

  /** Over the candidates that match the variant filter. */
  private Expression<Long> lowestPrice(
      Root<Product> product, CriteriaQuery<?> query, CriteriaBuilder builder) {
    Subquery<Long> prices = query.subquery(Long.class);
    Root<ProductVariant> variant = prices.from(ProductVariant.class);
    return prices
        .select(builder.min(variantFilter.effectivePrice(variant, builder)))
        .where(
            isCandidate(variant, product, prices, builder),
            variantFilter.matches(variant, prices, builder));
  }

  /** The same rule as {@link StorefrontSaree#candidates}. */
  private Predicate isCandidate(
      Root<ProductVariant> variant,
      Root<Product> product,
      AbstractQuery<?> query,
      CriteriaBuilder builder) {
    Predicate counts = counts(variant, product, builder);
    if (words.isEmpty()) {
      return counts;
    }
    Predicate anyQuoted =
        anyVariant(query, builder, other -> isQuoted(other, product, words.keySet(), builder));
    return builder.or(
        isQuoted(variant, product, words.keySet(), builder),
        builder.and(counts, builder.not(anyQuoted)));
  }

  /** Whether one of the words is the whole code of this active variant. */
  private static Predicate isQuoted(
      Root<ProductVariant> variant,
      Root<Product> product,
      Set<String> words,
      CriteriaBuilder builder) {
    return builder.and(
        isActiveOf(product, variant, builder), variant.get("code").in(SearchWords.asCodes(words)));
  }

  private static Predicate anyCountingVariant(
      Root<Product> product,
      AbstractQuery<?> query,
      CriteriaBuilder builder,
      Function<Root<ProductVariant>, Predicate> rule) {
    return anyVariant(
        query,
        builder,
        variant -> builder.and(counts(variant, product, builder), rule.apply(variant)));
  }

  private static Predicate anyVariant(
      AbstractQuery<?> query,
      CriteriaBuilder builder,
      Function<Root<ProductVariant>, Predicate> rule) {
    Subquery<Integer> matching = query.subquery(Integer.class);
    Root<ProductVariant> variant = matching.from(ProductVariant.class);
    return builder.exists(matching.select(builder.literal(1)).where(rule.apply(variant)));
  }

  /** The same rule as {@link StorefrontSaree#countingVariants}. */
  private static Predicate counts(
      Root<ProductVariant> variant, Root<Product> product, CriteriaBuilder builder) {
    return builder.and(
        isActiveOf(product, variant, builder),
        builder.or(
            builder.gt(variant.<Integer>get(STOCK_ON_HAND), 0),
            builder.isNotNull(product.get(SOLD_OUT_AT))));
  }

  private static Predicate isActiveOf(
      Root<Product> product, Root<ProductVariant> variant, CriteriaBuilder builder) {
    return builder.and(
        builder.equal(variant.get("product"), product), builder.isTrue(variant.get("active")));
  }
}
