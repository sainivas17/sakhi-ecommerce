package com.sareestore.product.domain;

import com.sareestore.taxonomy.domain.TermType;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * What a shopper narrows the list to (SPEC §7.2). Empty, null and false do not narrow it.
 *
 * @param slugs the chosen terms by type, all of them types shoppers can filter by
 * @param minPricePaise inclusive
 * @param maxPricePaise inclusive
 * @param search words to look for, as typed
 */
public record StorefrontFilter(
    Map<TermType, Set<String>> slugs,
    Long minPricePaise,
    Long maxPricePaise,
    boolean onSale,
    boolean featured,
    String search) {

  public StorefrontFilter {
    slugs = Map.copyOf(slugs);
  }

  /** The values of one filter, without repeats. */
  public static Set<String> values(Collection<String> values) {
    return values == null ? Set.of() : Set.copyOf(values);
  }
}
