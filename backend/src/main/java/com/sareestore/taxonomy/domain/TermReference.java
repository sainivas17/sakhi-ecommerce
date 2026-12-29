package com.sareestore.taxonomy.domain;

import java.util.UUID;

/** A term as other features see it. Only colours have a {@code colourHex}. */
public record TermReference(
    UUID id,
    TermType type,
    String name,
    String slug,
    int sortOrder,
    boolean active,
    String colourHex) {

  static TermReference from(Term term) {
    return new TermReference(
        term.id(),
        term.type(),
        term.name(),
        term.slug(),
        term.sortOrder(),
        term.isActive(),
        term.colourHex());
  }
}
