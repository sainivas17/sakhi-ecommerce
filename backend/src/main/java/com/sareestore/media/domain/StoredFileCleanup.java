package com.sareestore.media.domain;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Deletes files that are no longer needed. */
@Component
class StoredFileCleanup {

  private static final Logger LOG = LoggerFactory.getLogger(StoredFileCleanup.class);

  private final UploadService uploadService;
  private final ObjectStorage objectStorage;
  private final UploadProperties uploadProperties;
  private final Clock clock;

  StoredFileCleanup(
      UploadService uploadService,
      ObjectStorage objectStorage,
      UploadProperties uploadProperties,
      Clock clock) {
    this.uploadService = uploadService;
    this.objectStorage = objectStorage;
    this.uploadProperties = uploadProperties;
    this.clock = clock;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  void deleteFiles(ImagesDeleted deleted) {
    deleted.storageKeys().forEach(uploadService::discard);
  }

  /** Uploads that nobody confirmed in time. One that cannot be deleted does not stop the rest. */
  @Scheduled(cron = "${sareestore.uploads.cleanup-cron}")
  void deleteAbandonedUploads() {
    Instant tooOld = Instant.now(clock).minus(uploadProperties.pendingLifetime());
    List<String> abandoned = objectStorage.keysStoredBefore(tooOld, PendingUploadKey.PREFIX);
    abandoned.forEach(uploadService::discard);
    LOG.info("Cleaned up {} uploads that were never confirmed", abandoned.size());
  }
}
