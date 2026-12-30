package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.common.error.InvalidFieldException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VariantColoursTest {

  private static final Map<UUID, String> SLUGS = new ConcurrentHashMap<>();

  private static final String RED = "red";
  private static final String GOLD = "gold";
  private static final String RED_AND_GOLD = "red-gold";

  @Test
  void of_joinsTheSlugsInOrder() {
    assertThat(of(RED, GOLD).key()).isEqualTo("red_gold");
    assertThat(of(GOLD, RED).key()).isEqualTo("gold_red");
  }

  @Test
  void of_givesOneTwoWordColourAnotherKeyThanTwoColours() {
    assertThat(of(RED_AND_GOLD).key()).isEqualTo("red-gold");
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 6})
  void of_withNoneOrTooManyColours_isInvalid(int count) {
    String[] slugs =
        IntStream.range(0, count).mapToObj(number -> "colour-" + number).toArray(String[]::new);

    assertThatThrownBy(() -> of(slugs)).isInstanceOf(InvalidFieldException.class);
  }

  @Test
  void of_withARepeatedColour_isInvalid() {
    assertThatThrownBy(() -> of(RED, GOLD, RED)).isInstanceOf(InvalidFieldException.class);
  }

  @Test
  void of_withAColourAsBodyAndBorder_hasItInTheKeyTwice() {
    List<VariantColour> colours = List.of(red(ColourPart.BORDER), red(ColourPart.BODY));

    assertThat(VariantColours.of(colours, SLUGS::get).key()).isEqualTo("red_red");
  }

  @Test
  void of_withAColourInOnePartAndWithoutPart_isInvalid() {
    List<VariantColour> colours = List.of(red(ColourPart.BODY), red(null));

    assertThatThrownBy(() -> VariantColours.of(colours, SLUGS::get))
        .isInstanceOf(InvalidFieldException.class);
  }

  @Test
  void hexOr_isTheShadeOrElseTheListColour() {
    assertThat(red(null).hexOr("#B3202A")).isEqualTo("#B3202A");
    assertThat(new VariantColour(idOf(RED), null, "#D98880").hexOr("#B3202A")).isEqualTo("#D98880");
  }

  private static VariantColour red(ColourPart part) {
    return new VariantColour(idOf(RED), part, null);
  }

  /** Colours without parts. */
  private static VariantColours of(String... slugs) {
    List<VariantColour> colours =
        Arrays.stream(slugs).map(slug -> new VariantColour(idOf(slug), null, null)).toList();
    return VariantColours.of(colours, SLUGS::get);
  }

  /** The same id for the same slug. */
  private static UUID idOf(String slug) {
    UUID id = UUID.nameUUIDFromBytes(slug.getBytes(StandardCharsets.UTF_8));
    SLUGS.put(id, slug);
    return id;
  }
}
