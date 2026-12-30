package com.sareestore.product.domain;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.media.domain.ImageDetails;
import com.sareestore.media.domain.ImageLabel;
import com.sareestore.media.domain.PendingUploadKey;
import com.sareestore.media.domain.PreparedUpload;
import com.sareestore.media.domain.StoredFile;
import com.sareestore.media.domain.TooManyImagesException;
import com.sareestore.media.domain.UploadNotFoundException;
import com.sareestore.media.domain.UploadService;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Takes a new photo of a variant from the browser to the database (SPEC §7.3, Images). It has no
 * transaction of its own: storage is slow, so only the steps in {@link VariantImageService} have
 * one.
 */
@Service
public class VariantUploadService {

  private final VariantImageService variantImageService;
  private final UploadService uploadService;

  VariantUploadService(VariantImageService variantImageService, UploadService uploadService) {
    this.variantImageService = variantImageService;
    this.uploadService = uploadService;
  }

  /** Lets the browser upload one photo straight to storage. */
  public PreparedUpload prepare(UUID variantId, String contentType, long bytes) {
    variantImageService.requireRoom(variantId);
    return uploadService.prepare(variantId, contentType, bytes);
  }

  /**
   * Checks an uploaded photo and adds it. Confirming the same upload again, after a double tap or a
   * lost response, returns the photo that was saved the first time.
   *
   * @throws InvalidFieldException if there is no such upload, or it is not a photo we accept
   */
  public SavedImage confirm(
      UUID adminUserId, UUID variantId, String storageKey, String altText, ImageLabel label) {
    PendingUploadKey key = PendingUploadKey.parse(storageKey, variantId);
    Optional<ImageDetails> saved = variantImageService.findSaved(variantId, key.finalKey());
    if (saved.isPresent()) {
      return SavedImage.before(saved.get());
    }
    try {
      variantImageService.requireRoom(variantId);
      SavedImage added =
          add(adminUserId, variantId, uploadService.accept(key), altText.strip(), label);
      uploadService.forget(key);
      return added;
    } catch (UploadNotFoundException | TooManyImagesException exception) {
      // The same request, sent twice at once, may have been first: it takes the file and the room.
      return variantImageService
          .findSaved(variantId, key.finalKey())
          .map(SavedImage::before)
          .orElseThrow(() -> exception);
    }
  }

  private SavedImage add(
      UUID adminUserId, UUID variantId, StoredFile file, String altText, ImageLabel label) {
    boolean finished = false;
    try {
      SavedImage added = variantImageService.add(adminUserId, variantId, file, altText, label);
      finished = true;
      return added;
    } finally {
      if (!finished && variantImageService.findSaved(variantId, file.storageKey()).isEmpty()) {
        uploadService.discard(file.storageKey());
      }
    }
  }
}
