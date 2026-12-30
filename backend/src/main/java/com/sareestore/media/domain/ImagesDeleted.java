package com.sareestore.media.domain;

import java.util.List;

/** Images whose files must go too, once the transaction that deleted them commits. */
record ImagesDeleted(List<String> storageKeys) {

  ImagesDeleted {
    storageKeys = List.copyOf(storageKeys);
  }
}
