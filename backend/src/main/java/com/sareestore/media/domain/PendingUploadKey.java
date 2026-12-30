package com.sareestore.media.domain;

import com.sareestore.common.error.InvalidFieldException;
import java.util.UUID;

/**
 * Where a file waits until it is confirmed: {@code pending/<variant>/<file id>}. The id is fully
 * random and stays the same in the final key, so confirming twice leads to the same photo.
 */
public record PendingUploadKey(UUID variantId, UUID fileId) {

  /** Files that are not confirmed. The bucket must not serve these to the public. */
  static final String PREFIX = "pending/";

  /** Files of saved photos. */
  static final String FINAL_PREFIX = "images/";

  /** The request field that holds a key. */
  static final String FIELD = "storageKey";

  static PendingUploadKey createFor(UUID variantId) {
    return new PendingUploadKey(variantId, UUID.randomUUID());
  }

  /**
   * Reads a key sent by a browser.
   *
   * @throws InvalidFieldException if it is not a key made for this variant
   */
  public static PendingUploadKey parse(String storageKey, UUID variantId) {
    String prefix = PREFIX + variantId + "/";
    if (storageKey.startsWith(prefix)) {
      String fileId = storageKey.substring(prefix.length());
      PendingUploadKey key = new PendingUploadKey(variantId, uuidOrNil(fileId));
      if (key.value().equals(storageKey)) {
        return key;
      }
    }
    throw new InvalidFieldException(FIELD, "is not an upload for this colour");
  }

  public String value() {
    return PREFIX + variantId + "/" + fileId;
  }

  public String finalKey() {
    return FINAL_PREFIX + fileId;
  }

  /** The nil id never equals the text it came from, unless that was the nil id itself. */
  private static UUID uuidOrNil(String text) {
    try {
      return UUID.fromString(text);
    } catch (IllegalArgumentException notAnId) {
      return new UUID(0, 0);
    }
  }
}
