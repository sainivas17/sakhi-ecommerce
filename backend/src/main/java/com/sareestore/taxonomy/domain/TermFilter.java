package com.sareestore.taxonomy.domain;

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

  private static final char ESCAPE = '\\';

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
          builder.like(builder.lower(term.get("name")), containing(namePart.strip()), ESCAPE));
    }
    return predicates.toArray(Predicate[]::new);
  }

  /** The characters LIKE treats as wildcards are escaped, so they match themselves. */
  private static String containing(String text) {
    String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    return "%" + escaped.toLowerCase(Locale.ROOT) + "%";
  }
}
