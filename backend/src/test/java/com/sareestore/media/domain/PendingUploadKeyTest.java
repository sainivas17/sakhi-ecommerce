package com.sareestore.media.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.common.error.InvalidFieldException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PendingUploadKeyTest {

  private static final UUID VARIANT = UUID.fromString("0190a000-0000-7000-8000-000000000001");

  @Test
  void parse_whenMadeForTheVariant_givesTheSameKey() {
    PendingUploadKey key = PendingUploadKey.createFor(VARIANT);

    assertThat(PendingUploadKey.parse(key.value(), VARIANT)).isEqualTo(key);
    assertThat(key.finalKey()).isEqualTo("images/" + key.fileId());
  }

  @Test
  void createFor_usesAFullyRandomId() {
    assertThat(PendingUploadKey.createFor(VARIANT).fileId().version()).isEqualTo(4);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "images/7b0e2a52-5d0c-4c55-9b57-1b6f4f0f7c11",
        "pending/7b0e2a52-5d0c-4c55-9b57-1b6f4f0f7c11/7b0e2a52-5d0c-4c55-9b57-1b6f4f0f7c11",
        "pending/0190a000-0000-7000-8000-000000000001/",
        "pending/0190a000-0000-7000-8000-000000000001/photo",
        "pending/0190a000-0000-7000-8000-000000000001/../images/file",
        "pending/0190a000-0000-7000-8000-000000000001/1-1-1-1-1"
      })
  void parse_whenNotMadeForTheVariant_isRejected(String storageKey) {
    assertThatThrownBy(() -> PendingUploadKey.parse(storageKey, VARIANT))
        .isInstanceOf(InvalidFieldException.class);
  }
}
