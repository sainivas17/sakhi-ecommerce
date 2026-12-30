package com.sareestore.media.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoredFileCleanupTest {

  @Test
  void deleteAbandonedUploads_whenOneCannotBeDeleted_deletesTheOthers() {
    ObjectStorage objectStorage = mock();
    UploadProperties properties =
        new UploadProperties(Duration.ofMinutes(10), Duration.ofDays(1), "-", 1);
    UploadService uploadService = new UploadService(objectStorage, mock(), properties);
    StoredFileCleanup cleanup =
        new StoredFileCleanup(uploadService, objectStorage, properties, Clock.systemUTC());
    when(objectStorage.keysStoredBefore(any(), eq("pending/")))
        .thenReturn(List.of("pending/stuck", "pending/other"));
    doThrow(new StorageUnavailableException(new IllegalStateException("refused")))
        .when(objectStorage)
        .delete("pending/stuck");

    cleanup.deleteAbandonedUploads();

    verify(objectStorage).delete("pending/other");
  }
}
