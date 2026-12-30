package com.sareestore.media.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The variant already has as many images as it may have. */
public class TooManyImagesException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public TooManyImagesException() {
    super(
        ErrorCode.CONFLICT,
        "This colour already has %d photos. Delete one first."
            .formatted(ImageService.MAX_IMAGES_PER_VARIANT));
  }
}
