package com.sareestore.product.domain;

import com.sareestore.common.text.LikePatterns;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** What the admin list is narrowed to. A null or blank value does not narrow it. */
public record ProductFilter(Visibility visibility, UUID categoryId, String nameOrCodePart) {

  Specification<Product> toSpecification() {
    return (product, query, builder) -> builder.and(predicates(product, builder));
  }

  private Predicate[] predicates(Root<Product> product, CriteriaBuilder builder) {
    List<Predicate> predicates = new ArrayList<>();
    if (visibility != null) {
      predicates.add(builder.equal(product.get("visibility"), visibility));
    }
    if (categoryId != null) {
      predicates.add(builder.equal(product.get("categoryId"), categoryId));
    }
    if (StringUtils.hasText(nameOrCodePart)) {
      predicates.add(nameOrCodeContains(nameOrCodePart.strip(), product, builder));
    }
    return predicates.toArray(Predicate[]::new);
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
