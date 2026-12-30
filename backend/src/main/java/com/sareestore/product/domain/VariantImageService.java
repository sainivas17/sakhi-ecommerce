package com.sareestore.product.domain;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.media.domain.ImageDetails;
import com.sareestore.media.domain.ImageLabel;
import com.sareestore.media.domain.ImageNotFoundException;
import com.sareestore.media.domain.ImageService;
import com.sareestore.media.domain.StoredFile;
import com.sareestore.media.domain.TooManyImagesException;
import com.sareestore.product.persistence.ProductVariantRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The photos of a variant (SPEC §7.3, Images). Every change locks the product, keeps a published
 * one complete and is audit-logged. {@link VariantUploadService} brings in the files.
 */
@Service
public class VariantImageService {

  static final String ADDED = "IMAGE_ADDED";
  static final String UPDATED = "IMAGE_UPDATED";
  static final String DELETED = "IMAGE_DELETED";
  static final String REORDERED = "IMAGES_REORDERED";

  private final ProductVariantRepository productVariantRepository;
  private final ProductLocks productLocks;
  private final PublishRules publishRules;
  private final ImageService imageService;
  private final AuditService auditService;

  VariantImageService(
      ProductVariantRepository productVariantRepository,
      ProductLocks productLocks,
      PublishRules publishRules,
      ImageService imageService,
      AuditService auditService) {
    this.productVariantRepository = productVariantRepository;
    this.productLocks = productLocks;
    this.publishRules = publishRules;
    this.imageService = imageService;
    this.auditService = auditService;
  }

  /**
   * Checks that a variant exists and can have one more photo.
   *
   * @throws TooManyImagesException if it is full
   */
  @Transactional(readOnly = true)
  public void requireRoom(UUID variantId) {
    if (productVariantRepository.findProductId(variantId).isEmpty()) {
      throw new VariantNotFoundException();
    }
    imageService.requireRoom(variantId);
  }

  /** The photo of a variant that uses a stored file, if it was saved before. */
  @Transactional(readOnly = true)
  public Optional<ImageDetails> findSaved(UUID variantId, String storageKey) {
    return imageService
        .findByStorageKey(storageKey)
        .filter(image -> image.variantId().equals(variantId));
  }

  /** The photos of each of these variants, in display order. */
  @Transactional(readOnly = true)
  public Map<UUID, List<ImageDetails>> imagesOf(Set<UUID> variantIds) {
    return imageService.imagesOf(variantIds);
  }

  /**
   * Adds a photo, or returns the one that already uses this file.
   *
   * @throws TooManyImagesException if the variant is full
   */
  @Transactional
  public SavedImage add(
      UUID adminUserId, UUID variantId, StoredFile file, String altText, ImageLabel label) {
    productLocks.lockByVariant(variantId);
    Optional<ImageDetails> existing = imageService.findByStorageKey(file.storageKey());
    if (existing.isPresent()) {
      return SavedImage.before(existing.get());
    }
    ImageDetails added = imageService.add(variantId, file, altText, label);
    auditService.recordCreation(
        adminUserId, ADDED, AuditSnapshots.IMAGE, added.id(), AuditSnapshots.of(added));
    return SavedImage.now(added);
  }

  /**
   * Changes the alt text, the label, whether it is the primary photo, or several of these.
   *
   * @throws ImageNotFoundException if the variant has no such photo
   * @throws ProductNotPublishableException if a published product would become incomplete
   */
  @Transactional
  public ImageDetails update(UUID adminUserId, UUID variantId, UUID imageId, ImageEdit edit) {
    ProductWithVariants current = productLocks.lockByVariant(variantId);
    ImageDetails before = imageService.get(variantId, imageId);
    edit.newAltText().ifPresent(altText -> imageService.describe(variantId, imageId, altText));
    edit.newLabel().ifPresent(change -> imageService.relabel(variantId, imageId, change.label()));
    if (edit.makesPrimary()) {
      imageService.makePrimary(variantId, imageId);
    }
    publishRules.requireStillComplete(current);
    ImageDetails after = imageService.get(variantId, imageId);
    if (!after.equals(before)) {
      auditService.recordChange(
          adminUserId,
          UPDATED,
          AuditSnapshots.IMAGE,
          imageId,
          AuditSnapshots.of(before),
          AuditSnapshots.of(after));
    }
    return after;
  }

  /**
   * Puts the photos of a variant in the given order.
   *
   * @throws InvalidFieldException if {@code imageIds} is not every photo exactly once
   */
  @Transactional
  public void reorder(UUID adminUserId, UUID variantId, List<UUID> imageIds) {
    productLocks.lockByVariant(variantId);
    List<UUID> before = imageService.reorder(variantId, imageIds);
    if (!imageIds.equals(before)) {
      auditService.recordChange(
          adminUserId,
          REORDERED,
          AuditSnapshots.VARIANT,
          variantId,
          AuditSnapshots.imageOrderOf(before),
          AuditSnapshots.imageOrderOf(imageIds));
    }
  }

  /**
   * Deletes a photo.
   *
   * @throws ImageNotFoundException if the variant has no such photo
   * @throws ProductNotPublishableException if a published product would become incomplete
   */
  @Transactional
  public void delete(UUID adminUserId, UUID variantId, UUID imageId) {
    ProductWithVariants current = productLocks.lockByVariant(variantId);
    ImageDetails image = imageService.get(variantId, imageId);
    imageService.delete(variantId, imageId);
    publishRules.requireStillComplete(current);
    auditService.recordDeletion(
        adminUserId, DELETED, AuditSnapshots.IMAGE, imageId, AuditSnapshots.of(image));
  }
}
