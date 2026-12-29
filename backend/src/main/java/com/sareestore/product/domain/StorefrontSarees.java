package com.sareestore.product.domain;

import com.sareestore.media.domain.ImageService;
import com.sareestore.product.persistence.ProductVariantRepository;
import com.sareestore.taxonomy.domain.TermService;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Adds variants, terms and photos to products, with one query each however many there are. */
@Component
class StorefrontSarees {

  /** Keeps the display order within both groups, because the first of equals wins. */
  private static final Comparator<ProductVariant> AVAILABLE_FIRST =
      Comparator.comparing(variant -> variant.availability() != Availability.AVAILABLE);

  private final ProductVariantRepository productVariantRepository;
  private final TermService termService;
  private final ImageService imageService;

  StorefrontSarees(
      ProductVariantRepository productVariantRepository,
      TermService termService,
      ImageService imageService) {
    this.productVariantRepository = productVariantRepository;
    this.termService = termService;
    this.imageService = imageService;
  }

  /**
   * For lists: each product shows its first available variant that matches the filter. If the code
   * of one was searched for, only that one can be shown.
   */
  List<StorefrontSaree> summaries(
      List<Product> products, VariantFilter filter, Set<String> searchWords) {
    Map<UUID, List<ProductVariant>> variants = activeVariants(idsOf(products));
    return summaries(
        products.stream()
            .map(product -> displayVariant(variants.get(product.id()), filter, searchWords))
            .toList(),
        variants,
        filter.now());
  }

  /** For lists: one entry for each of these variants, which is then the one shown. */
  List<StorefrontSaree> summariesShowing(List<ProductVariant> shown, Instant now) {
    Set<UUID> productIds =
        shown.stream()
            .map(variant -> variant.product().id())
            .collect(Collectors.toUnmodifiableSet());
    return summaries(shown, activeVariants(productIds), now);
  }

  /** With the photos of every variant. The product's occasions must be loaded. */
  StorefrontSaree detail(Product product, Instant now) {
    List<ProductVariant> variants = activeVariants(Set.of(product.id())).get(product.id());
    Set<UUID> termIds = new HashSet<>(TermChoices.usedBy(product));
    termIds.addAll(termsOf(variants));
    return new StorefrontSaree(
        product,
        variants,
        displayVariant(variants, VariantFilter.none(now), Set.of()),
        termService.references(termIds),
        imageService.photosOf(variantIds(variants)),
        now);
  }

  private List<StorefrontSaree> summaries(
      List<ProductVariant> shown, Map<UUID, List<ProductVariant>> variants, Instant now) {
    if (shown.isEmpty()) {
      return List.of();
    }
    Set<UUID> termIds =
        new HashSet<>(termsOf(variants.values().stream().flatMap(Collection::stream).toList()));
    shown.forEach(variant -> termIds.add(variant.product().categoryId()));
    var terms = termService.references(termIds);
    var photos = imageService.photosOf(variantIds(shown));
    return shown.stream()
        .map(variant ->
            new StorefrontSaree(
                variant.product(),
                variants.get(variant.product().id()),
                variant,
                terms,
                photos,
                now))
        .toList();
  }

  private Map<UUID, List<ProductVariant>> activeVariants(Set<UUID> productIds) {
    return productIds.isEmpty()
        ? Map.of()
        : productVariantRepository.findActiveWithColours(productIds).stream()
            .collect(Collectors.groupingBy(variant -> variant.product().id()));
  }

  private static ProductVariant displayVariant(
      List<ProductVariant> active, VariantFilter filter, Set<String> searchWords) {
    return StorefrontSaree.candidates(active, searchWords).stream()
        .filter(filter::matches)
        .min(AVAILABLE_FIRST)
        .orElseThrow();
  }

  private static Set<UUID> termsOf(List<ProductVariant> variants) {
    return variants.stream()
        .flatMap(variant ->
            Stream.concat(
                variant.colourIds().stream(), Stream.of(variant).map(StorefrontSarees::saleLabel)))
        .filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableSet());
  }

  private static UUID saleLabel(ProductVariant variant) {
    return variant.pricing().saleLabelId();
  }

  private static Set<UUID> idsOf(List<Product> products) {
    return products.stream().map(Product::id).collect(Collectors.toUnmodifiableSet());
  }

  private static Set<UUID> variantIds(List<ProductVariant> variants) {
    return variants.stream().map(ProductVariant::id).collect(Collectors.toUnmodifiableSet());
  }
}
