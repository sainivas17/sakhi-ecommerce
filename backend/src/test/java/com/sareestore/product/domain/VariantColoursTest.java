package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.taxonomy.domain.TermReference;
import com.sareestore.taxonomy.domain.TermType;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VariantColoursTest {

  private static final TermReference RED = colour("red");
  private static final TermReference GOLD = colour("gold");
  private static final TermReference RED_AND_GOLD = colour("red-gold");

  @Test
  void of_joinsTheSlugsInOrder() {
    assertThat(VariantColours.of(List.of(RED, GOLD)).key()).isEqualTo("red_gold");
    assertThat(VariantColours.of(List.of(GOLD, RED)).key()).isEqualTo("gold_red");
  }

  @Test
  void of_givesOneTwoWordColourAnotherKeyThanTwoColours() {
    assertThat(VariantColours.of(List.of(RED_AND_GOLD)).key()).isEqualTo("red-gold");
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 6})
  void of_withNoneOrTooManyColours_isInvalid(int count) {
    List<TermReference> colours =
        IntStream.range(0, count).mapToObj(number -> colour("colour-" + number)).toList();

    assertThatThrownBy(() -> VariantColours.of(colours)).isInstanceOf(InvalidFieldException.class);
  }

  @Test
  void of_withARepeatedColour_isInvalid() {
    assertThatThrownBy(() -> VariantColours.of(List.of(RED, GOLD, RED)))
        .isInstanceOf(InvalidFieldException.class);
  }

  private static TermReference colour(String slug) {
    return new TermReference(UUID.randomUUID(), TermType.COLOUR, slug, slug, 1, true, "#B3202A");
  }
}
