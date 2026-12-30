package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The colours of one variant in order, main colour first, and the key made from them, such as
 * {@code red_gold}. Slugs never contain the separator, so different colours never share a key.
 * Parts and shades are not in the key.
 */
public record VariantColours(List<VariantColour> colours, String key) {

  public static final int MIN = 1;
  public static final int MAX = 5;

  static final String FIELD = "colours";
  static final String KEY_SEPARATOR = "_";

  private static final Set<ColourPart> EVERY_PART = Set.of(ColourPart.values());

  public VariantColours {
    colours = List.copyOf(colours);
  }

  /**
   * Makes the key from the slugs, in the order given.
   *
   * @param slugOf gives the slug of a term
   * @throws InvalidFieldException if there are not 1 to 5 colours, or one is repeated other than as
   *     one body and one border
   */
  public static VariantColours of(List<VariantColour> colours, Function<UUID, String> slugOf) {
    if (colours.size() < MIN || colours.size() > MAX) {
      throw new InvalidFieldException(FIELD, "must hold %d to %d colours".formatted(MIN, MAX));
    }
    colours.stream()
        .collect(Collectors.groupingBy(VariantColour::termId))
        .values()
        .forEach(VariantColours::requireOnceOrBodyAndBorder);
    return new VariantColours(
        colours,
        colours.stream()
            .map(VariantColour::termId)
            .map(slugOf)
            .collect(Collectors.joining(KEY_SEPARATOR)));
  }

  private static void requireOnceOrBodyAndBorder(Collection<VariantColour> sameTerm) {
    if (sameTerm.size() == 1) {
      return;
    }
    boolean onePerPart =
        sameTerm.size() == EVERY_PART.size()
            && sameTerm.stream()
                .map(VariantColour::part)
                .collect(Collectors.toSet())
                .equals(EVERY_PART);
    if (!onePerPart) {
      throw new InvalidFieldException(
          FIELD, "must not repeat a colour, except as one BODY and one BORDER");
    }
  }

  List<UUID> termIds() {
    return colours.stream().map(VariantColour::termId).toList();
  }
}
