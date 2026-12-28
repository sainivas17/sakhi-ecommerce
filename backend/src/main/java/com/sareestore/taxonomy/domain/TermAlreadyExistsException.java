package com.sareestore.taxonomy.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;

/** The type already has a term with the slug a new one would get. */
public class TermAlreadyExistsException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private TermAlreadyExistsException(String clientSafeMessage) {
    super(ErrorCode.CONFLICT, clientSafeMessage);
  }

  /** Names the existing term, which may have been renamed since its slug was made. */
  static TermAlreadyExistsException of(Term existing) {
    String message =
        existing.isActive()
            ? "\"%s\" already exists in this list."
            : "\"%s\" already exists in this list but is turned off. Ask an owner to turn it on.";
    return new TermAlreadyExistsException(message.formatted(existing.name()));
  }

  /** Someone else added it at the same moment. */
  static TermAlreadyExistsException addedMeanwhile() {
    return new TermAlreadyExistsException("This term was just added by someone else.");
  }
}
