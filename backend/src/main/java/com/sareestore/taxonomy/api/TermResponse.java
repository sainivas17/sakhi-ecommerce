package com.sareestore.taxonomy.api;

import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

/** A term as admins see it. */
public record TermResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = RequiredMode.REQUIRED) TermType type,
    @Schema(requiredMode = RequiredMode.REQUIRED) String name,
    @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
    @Schema(requiredMode = RequiredMode.REQUIRED) int sortOrder,
    @Schema(requiredMode = RequiredMode.REQUIRED) boolean isActive,
    @Schema(
            description = "Only colours have one",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String colourHex) {

  static TermResponse from(Term term) {
    return new TermResponse(
        term.id(),
        term.type(),
        term.name(),
        term.slug(),
        term.sortOrder(),
        term.isActive(),
        term.colourHex());
  }
}
