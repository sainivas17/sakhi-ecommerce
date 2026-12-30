package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.taxonomy.domain.TermReference;
import com.sareestore.taxonomy.domain.TermService;
import com.sareestore.taxonomy.domain.TermType;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Checks the terms an admin chose. Each must exist and have the right type. A term that is turned
 * off can stay where it is already used, but cannot be newly chosen (SPEC §6, term).
 */
@Component
class TermChoices {

  private final TermService termService;

  TermChoices(TermService termService) {
    this.termService = termService;
  }

  /** The terms a product points to. */
  static Set<UUID> usedBy(Product product) {
    return Stream.concat(
            product.occasionIds().stream(),
            Stream.of(product.categoryId(), product.fabricId(), product.careId())
                .filter(Objects::nonNull))
        .collect(Collectors.toUnmodifiableSet());
  }

  /** The sale labels a product's variants point to. */
  static Set<UUID> saleLabelsUsedBy(List<ProductVariant> variants) {
    return variants.stream()
        .map(variant -> variant.pricing().saleLabelId())
        .filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * @param alreadyUsed terms the product points to now
   * @throws InvalidFieldException naming the first field with a wrong term
   */
  void requireValid(ProductDetails details, Set<UUID> alreadyUsed) {
    Set<UUID> chosen = new HashSet<>(details.occasionIds());
    Stream.of(details.categoryId(), details.fabricId(), details.careId())
        .filter(Objects::nonNull)
        .forEach(chosen::add);
    Choice choice = new Choice(termService.references(chosen), alreadyUsed);
    choice.requireOptional("categoryId", TermType.CATEGORY, details.categoryId());
    choice.requireOptional("fabricId", TermType.FABRIC, details.fabricId());
    choice.requireOptional("careId", TermType.CARE, details.careId());
    details
        .occasionIds()
        .forEach(termId -> choice.require("occasionIds", TermType.OCCASION, termId));
  }

  /**
   * @throws InvalidFieldException if the sale label is not one that can be chosen
   */
  void requireValid(VariantPricing pricing, Set<UUID> alreadyUsed) {
    UUID saleLabelId = pricing.saleLabelId();
    if (saleLabelId != null) {
      new Choice(termService.references(Set.of(saleLabelId)), alreadyUsed)
          .require("saleLabelId", TermType.SALE_LABEL, saleLabelId);
    }
  }

  /**
   * The chosen colours, in the order given.
   *
   * @throws InvalidFieldException if they are not 1 to 5 colours that can be chosen, or one is
   *     repeated other than as one body and one border
   */
  VariantColours colours(List<VariantColour> colours, Set<UUID> alreadyUsed) {
    Set<UUID> termIds =
        colours.stream().map(VariantColour::termId).collect(Collectors.toUnmodifiableSet());
    Choice choice = new Choice(termService.references(termIds), alreadyUsed);
    return VariantColours.of(
        colours, termId -> choice.require(VariantColours.FIELD, TermType.COLOUR, termId).slug());
  }

  private record Choice(Map<UUID, TermReference> terms, Set<UUID> alreadyUsed) {

    void requireOptional(String field, TermType type, UUID termId) {
      if (termId != null) {
        require(field, type, termId);
      }
    }

    TermReference require(String field, TermType type, UUID termId) {
      TermReference term = terms.get(termId);
      if (term == null || term.type() != type) {
        throw new InvalidFieldException(field, "must be a term of type " + type);
      }
      if (!term.active() && !alreadyUsed.contains(termId)) {
        throw new InvalidFieldException(field, "\"%s\" is turned off".formatted(term.name()));
      }
      return term;
    }
  }
}
