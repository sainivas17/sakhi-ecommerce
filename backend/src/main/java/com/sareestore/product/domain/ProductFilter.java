package com.sareestore.product.domain;

import com.sareestore.common.text.LikePatterns;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** What the admin list is narrowed to. A null or blank value does not narrow it. */
public record ProductFilter(
    Visibility visibility, Availability availability, UUID categoryId, String nameOrCodePart) {

  private static final String ON_HAND = "stockOnHand";

  Specification<Product> toSpecification() {
    return (product, query, builder) -> builder.and(predicates(product, query, builder));
  }

  private Predicate[] predicates(
      Root<Product> product, CriteriaQuery<?> query, CriteriaBuilder builder) {
    List<Predicate> predicates = new ArrayList<>();
    if (visibility != null) {
      predicates.add(builder.equal(product.get("visibility"), visibility));
    }
    if (availability != null) {
      predicates.add(hasAvailability(product, query, builder));
    }
    if (categoryId != null) {
      predicates.add(builder.equal(product.get("categoryId"), categoryId));
    }
    if (StringUtils.hasText(nameOrCodePart)) {
      predicates.add(nameOrCodeContains(nameOrCodePart.strip(), product, builder));
    }
    return predicates.toArray(Predicate[]::new);
  }

  /** The same rules as {@link Availability#ofProduct}, in SQL so that pages stay full. */
  private Predicate hasAvailability(
      Root<Product> product, CriteriaQuery<?> query, CriteriaBuilder builder) {
    Predicate anyFree =
        anyActiveVariant(
            product,
            query,
            builder,
            variant -> builder.gt(variant.get(ON_HAND), variant.<Integer>get("stockReserved")));
    Predicate anyOnHand =
        anyActiveVariant(
            product, query, builder, variant -> builder.gt(variant.<Integer>get(ON_HAND), 0));
    return switch (availability) {
      case AVAILABLE -> anyFree;
      case RESERVED -> builder.and(anyOnHand, builder.not(anyFree));
      case SOLD_OUT -> builder.not(anyOnHand);
    };
  }

  private static Predicate anyActiveVariant(
      Root<Product> product,
      CriteriaQuery<?> query,
      CriteriaBuilder builder,
      Function<Root<ProductVariant>, Predicate> stockRule) {
    Subquery<Integer> matching = query.subquery(Integer.class);
    Root<ProductVariant> variant = matching.from(ProductVariant.class);
    matching
        .select(builder.literal(1))
        .where(
            builder.equal(variant.get("product"), product),
            builder.isTrue(variant.get("active")),
            stockRule.apply(variant));
    return builder.exists(matching);
  }

  /** ILIKE rather than lower(...), because only that can use the trigram index. */
  private static Predicate nameOrCodeContains(
      String part, Root<Product> product, CriteriaBuilder builder) {
    HibernateCriteriaBuilder postgres = (HibernateCriteriaBuilder) builder;
    String pattern = LikePatterns.containing(part);
    return builder.or(
        postgres.ilike(product.get("name"), pattern, LikePatterns.ESCAPE),
        postgres.ilike(product.get("code"), pattern, LikePatterns.ESCAPE));
  }
}
