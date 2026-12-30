package com.sareestore.media.domain;

import com.sareestore.common.error.InvalidFieldException;

/** No uploaded file is waiting under the key: never uploaded, deleted as too old, or used up. */
public class UploadNotFoundException extends InvalidFieldException {

  private static final long serialVersionUID = 1L;

  public UploadNotFoundException() {
    super(PendingUploadKey.FIELD, "has no uploaded file. Upload the photo again");
  }
}
