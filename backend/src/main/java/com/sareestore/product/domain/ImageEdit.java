package com.sareestore.product.domain;

import java.util.Optional;

/**
 * A change to a photo.
 *
 * @param altText null to leave it as it is
 * @param labelChange null to leave the label as it is
 */
public record ImageEdit(String altText, LabelChange labelChange, boolean makesPrimary) {

  public static final int MAX_ALT_TEXT_LENGTH = 250;

  Optional<String> newAltText() {
    return Optional.ofNullable(altText).map(String::strip);
  }

  Optional<LabelChange> newLabel() {
    return Optional.ofNullable(labelChange);
  }
}
