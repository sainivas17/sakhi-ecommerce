package com.sareestore.media.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The variant has no image with the id. */
public class ImageNotFoundException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public ImageNotFoundException() {
    super(ErrorCode.NOT_FOUND, "This photo does not exist.");
  }
}
