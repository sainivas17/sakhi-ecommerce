package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.taxonomy.domain.TermReference;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The colours of one variant in order, main colour first, and the key made from them, such as
 * {@code red_gold}. Slugs never contain the separator, so different colours never share a key.
 */
public record VariantColours(List<UUID> termIds, String key) {

  public static final int MIN = 1;
  public static final int MAX = 5;

  static final String FIELD = "colourIds";
  static final String KEY_SEPARATOR = "_";

  public VariantColours {
    termIds = List.copyOf(termIds);
  }

  /**
   * Makes the key from the slugs, in the order given.
   *
   * @throws InvalidFieldException if there are not 1 to 5 colours, or one is repeated
   */
  public static VariantColours of(List<TermReference> colours) {
    List<UUID> termIds = colours.stream().map(TermReference::id).toList();
    if (termIds.size() < MIN || termIds.size() > MAX) {
      throw new InvalidFieldException(FIELD, "must hold %d to %d colours".formatted(MIN, MAX));
    }
    if (new HashSet<>(termIds).size() < termIds.size()) {
      throw new InvalidFieldException(FIELD, "must not repeat a colour");
    }
    return new VariantColours(
        termIds,
        colours.stream().map(TermReference::slug).collect(Collectors.joining(KEY_SEPARATOR)));
  }
}
