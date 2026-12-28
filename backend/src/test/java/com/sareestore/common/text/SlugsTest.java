package com.sareestore.common.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SlugsTest {

  @ParameterizedTest
  @CsvSource({
    "Silk, silk",
    "Red & gold, red-gold",
    "'  Dry clean only. ', dry-clean-only",
    "Café crème, cafe-creme",
    "50% off!, 50-off",
    "పట్టు Silk, silk"
  })
  void from_keepsOnlyLatinLettersAndDigits(String name, String slug) {
    assertThat(Slugs.from(name)).isEqualTo(slug);
  }

  @ParameterizedTest
  @ValueSource(strings = {"పట్టు", "!!!", " ", ""})
  void from_withoutLatinLettersOrDigits_isEmpty(String name) {
    assertThat(Slugs.from(name)).isEmpty();
  }
}
