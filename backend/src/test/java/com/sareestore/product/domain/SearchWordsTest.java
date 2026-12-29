package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchWordsTest {

  @Test
  void in_splitsOnSpacesAndCommasInLowerCaseWithoutRepeats() {
    assertThat(SearchWords.in(" Red,  SILK red ")).containsExactly("red", "silk");
  }

  @Test
  void in_ignoresWordsForSareeNextToOthers() {
    assertThat(SearchWords.in("saree Sarees red sari saris")).containsExactly("red");
  }

  @Test
  void in_keepsAWordForSareeWhenNothingElseWasTyped() {
    assertThat(SearchWords.in("Saree")).containsExactly("saree");
  }

  @Test
  void in_withoutWords_isEmpty() {
    assertThat(SearchWords.in(null)).isEmpty();
    assertThat(SearchWords.in(" , ")).isEmpty();
  }
}
