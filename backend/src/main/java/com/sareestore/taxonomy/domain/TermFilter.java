package com.sareestore.taxonomy.domain;

import com.sareestore.common.text.LikePatterns;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** What the admin list is narrowed to. A null or blank value does not narrow it. */
public record TermFilter(TermType type, Boolean active, String namePart) {

  Specification<Term> toSpecification() {
    return (term, query, builder) -> builder.and(predicates(term, builder));
  }

  private Predicate[] predicates(Root<Term> term, CriteriaBuilder builder) {
    List<Predicate> predicates = new ArrayList<>();
    if (type != null) {
      predicates.add(builder.equal(term.get("type"), type));
    }
    if (active != null) {
      predicates.add(builder.equal(term.get("active"), active));
    }
    if (StringUtils.hasText(namePart)) {
      predicates.add(
          builder.like(
              builder.lower(term.get("name")),
              LikePatterns.containing(namePart.strip().toLowerCase(Locale.ROOT)),
              LikePatterns.ESCAPE));
    }
    return predicates.toArray(Predicate[]::new);
  }
}
