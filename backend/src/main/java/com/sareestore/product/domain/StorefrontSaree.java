package com.sareestore.product.domain;

import com.sareestore.media.domain.Photo;
import com.sareestore.taxonomy.domain.TermReference;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;

/**
 * A published product as shoppers see it at one moment.
 *
 * @param variants the active ones in display order, at least one
 * @param displayVariant the one a list shows
 * @param terms every term the product and these variants point to
 * @param photos by variant, the primary one first
 */
public record StorefrontSaree(
    Product product,
    List<ProductVariant> variants,
    ProductVariant displayVariant,
    Map<UUID, TermReference> terms,
    Map<UUID, List<Photo>> photos,
    Instant now) {

  public StorefrontSaree {
    variants = List.copyOf(variants);
    terms = Map.copyOf(terms);
    photos = Map.copyOf(photos);
  }

  /**
   * The variants that filters, the price range and the price sort look at: those not sold out, or
   * all of them when everything is (SPEC §5.2).
   */
  static List<ProductVariant> countingVariants(List<ProductVariant> active) {
    List<ProductVariant> inStock =
        active.stream().filter(variant -> variant.availability() != Availability.SOLD_OUT).toList();
    return inStock.isEmpty() ? active : inStock;
  }

  /**
   * The variants a list looks at: those whose whole code was searched for, or else those that count
   * (SPEC §7.2).
   */
  static List<ProductVariant> candidates(List<ProductVariant> active, Set<String> searchWords) {
    Set<String> codes = SearchWords.asCodes(searchWords);
    List<ProductVariant> quoted =
        active.stream().filter(variant -> codes.contains(variant.code())).toList();
    return quoted.isEmpty() ? countingVariants(active) : quoted;
  }

  static long minPricePaise(List<ProductVariant> active, Instant now) {
    return effectivePrices(active, now).min().orElseThrow();
  }

  private static LongStream effectivePrices(List<ProductVariant> active, Instant now) {
    return countingVariants(active).stream()
        .mapToLong(variant -> variant.pricing().at(now).effectivePricePaise());
  }

  public Availability availability() {
    return Availability.ofProduct(variants);
  }

  public long minPricePaise() {
    return minPricePaise(variants, now);
  }

  public long maxPricePaise() {
    return effectivePrices(variants, now).max().orElseThrow();
  }

  public CurrentPrice priceOf(ProductVariant variant) {
    return variant.pricing().at(now);
  }

  /** Null for a null id. */
  public TermReference term(UUID termId) {
    return termId == null ? null : terms.get(termId);
  }

  public List<Photo> photosOf(ProductVariant variant) {
    return photos.getOrDefault(variant.id(), List.of());
  }
}
