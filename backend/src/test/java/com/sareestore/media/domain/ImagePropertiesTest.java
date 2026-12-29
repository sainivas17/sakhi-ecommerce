package com.sareestore.media.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ImagePropertiesTest {

  @ParameterizedTest
  @ValueSource(strings = {"https://cdn.example.com/sarees", "https://cdn.example.com/sarees/"})
  void urlOf_addsTheKeyAfterOneSlash(String baseUrl) {
    assertThat(new ImageProperties(URI.create(baseUrl)).urlOf("a/b.jpg"))
        .isEqualTo("https://cdn.example.com/sarees/a/b.jpg");
  }
}
