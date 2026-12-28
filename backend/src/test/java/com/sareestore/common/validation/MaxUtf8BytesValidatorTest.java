package com.sareestore.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MaxUtf8BytesValidatorTest {

  @ParameterizedTest
  @CsvSource({"abcd,true", "abcde,false", "éé,true", "ééa,false", ",true"})
  void isValid_countsBytesRatherThanCharacters(String text, boolean expected) {
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      Validator validator = factory.getValidator();

      assertThat(validator.validate(new Sample(text)).isEmpty()).isEqualTo(expected);
    }
  }

  record Sample(@MaxUtf8Bytes(4) String text) {}
}
