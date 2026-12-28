package com.sareestore.taxonomy.domain;

import java.util.UUID;

/** A term as other features see it. */
public record TermReference(UUID id, TermType type, String name, String slug, boolean active) {

  static TermReference from(Term term) {
    return new TermReference(term.id(), term.type(), term.name(), term.slug(), term.isActive());
  }
}
