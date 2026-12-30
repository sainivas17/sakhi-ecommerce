package com.sareestore.media.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** Object storage did not answer, or refused a request it should accept. */
public final class StorageUnavailableException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  public StorageUnavailableException(Throwable cause) {
    super(ErrorCode.STORAGE_UNAVAILABLE, ErrorCode.STORAGE_UNAVAILABLE.defaultDetail());
    initCause(cause);
  }
}
