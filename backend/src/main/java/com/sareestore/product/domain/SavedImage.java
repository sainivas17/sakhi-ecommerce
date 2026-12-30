package com.sareestore.product.domain;

import com.sareestore.media.domain.ImageDetails;

/**
 * The photo of a confirmed upload.
 *
 * @param isNew false when an earlier request had already saved it
 */
public record SavedImage(ImageDetails image, boolean isNew) {

  static SavedImage now(ImageDetails image) {
    return new SavedImage(image, true);
  }

  static SavedImage before(ImageDetails image) {
    return new SavedImage(image, false);
  }
}
