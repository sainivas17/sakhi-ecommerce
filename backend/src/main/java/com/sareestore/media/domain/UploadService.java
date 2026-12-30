package com.sareestore.media.domain;

import com.sareestore.common.error.InvalidFieldException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Brings photos from a browser into storage. Makes network calls, so its methods refuse to run
 * inside a database transaction (STANDARDS §2.4).
 */
@Service
public class UploadService {

  public static final int MAX_BYTES = 8 * 1024 * 1024;

  private static final Logger LOG = LoggerFactory.getLogger(UploadService.class);

  private final ObjectStorage objectStorage;
  private final PhotoInspector photoInspector;
  private final UploadProperties uploadProperties;

  UploadService(
      ObjectStorage objectStorage,
      PhotoInspector photoInspector,
      UploadProperties uploadProperties) {
    this.objectStorage = objectStorage;
    this.photoInspector = photoInspector;
    this.uploadProperties = uploadProperties;
  }

  /** Lets a browser upload one file of this type and size for a variant. */
  @Transactional(propagation = Propagation.NEVER)
  public PreparedUpload prepare(UUID variantId, String contentType, long bytes) {
    return objectStorage.prepareUpload(
        PendingUploadKey.createFor(variantId).value(),
        contentType,
        bytes,
        uploadProperties.urlLifetime());
  }

  /**
   * Checks an uploaded file and stores it under its final key. It stores the bytes it checked, so
   * replacing the uploaded file meanwhile has no effect.
   *
   * @throws UploadNotFoundException if nothing was uploaded
   * @throws InvalidFieldException if the file is not a photo we accept
   */
  @Transactional(propagation = Propagation.NEVER)
  public StoredFile accept(PendingUploadKey key) {
    byte[] file =
        objectStorage.read(key.value(), MAX_BYTES + 1).orElseThrow(UploadNotFoundException::new);
    if (file.length > MAX_BYTES) {
      throw new InvalidFieldException(PendingUploadKey.FIELD, "must be 8 MB or smaller");
    }
    CheckedPhoto photo = photoInspector.inspect(file);
    String contentType = photo.format().contentType();
    objectStorage.save(key.finalKey(), file, contentType);
    return new StoredFile(key.finalKey(), photo.width(), photo.height(), file.length, contentType);
  }

  /** Removes the uploaded file once its photo is saved. */
  @Transactional(propagation = Propagation.NEVER)
  public void forget(PendingUploadKey key) {
    deleteOrLog(key.value());
  }

  /**
   * Removes a stored file that no photo uses. A failure leaves an unused file behind. Unlike the
   * others it can be called right after a commit, when Spring still counts the transaction as open.
   */
  public void discard(String storageKey) {
    deleteOrLog(storageKey);
  }

  private void deleteOrLog(String storageKey) {
    try {
      objectStorage.delete(storageKey);
    } catch (StorageUnavailableException exception) {
      LOG.warn("Could not delete the stored file {}", storageKey, exception);
    }
  }
}
