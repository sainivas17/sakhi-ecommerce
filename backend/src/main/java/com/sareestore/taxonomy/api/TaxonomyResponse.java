package com.sareestore.taxonomy.api;

import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.function.Function;

/** The filter values shoppers can choose from, each list in the owner's order. */
public record TaxonomyResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) List<FilterTerm> categories,
    @Schema(requiredMode = RequiredMode.REQUIRED) List<FilterTerm> fabrics,
    @Schema(requiredMode = RequiredMode.REQUIRED) List<FilterColour> colours,
    @Schema(requiredMode = RequiredMode.REQUIRED) List<FilterTerm> occasions) {

  public TaxonomyResponse {
    categories = List.copyOf(categories);
    fabrics = List.copyOf(fabrics);
    colours = List.copyOf(colours);
    occasions = List.copyOf(occasions);
  }

  static TaxonomyResponse from(List<Term> terms) {
    return new TaxonomyResponse(
        ofType(terms, TermType.CATEGORY, FilterTerm::from),
        ofType(terms, TermType.FABRIC, FilterTerm::from),
        ofType(terms, TermType.COLOUR, FilterColour::from),
        ofType(terms, TermType.OCCASION, FilterTerm::from));
  }

  private static <T> List<T> ofType(List<Term> terms, TermType type, Function<Term, T> toItem) {
    return terms.stream().filter(term -> term.type() == type).map(toItem).toList();
  }

  public record FilterTerm(
      @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
      @Schema(requiredMode = RequiredMode.REQUIRED) String name) {

    static FilterTerm from(Term term) {
      return new FilterTerm(term.slug(), term.name());
    }
  }

  public record FilterColour(
      @Schema(requiredMode = RequiredMode.REQUIRED) String slug,
      @Schema(requiredMode = RequiredMode.REQUIRED) String name,
      @Schema(requiredMode = RequiredMode.REQUIRED) String hex) {

    static FilterColour from(Term term) {
      return new FilterColour(term.slug(), term.name(), term.colourHex());
    }
  }
}
