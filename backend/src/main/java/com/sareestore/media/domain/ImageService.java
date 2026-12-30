package com.sareestore.media.domain;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.media.persistence.ProductImageRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The photos of variants, for other features. Whoever changes them locks the variant first and
 * checks the rules for published products.
 */
@Service
public class ImageService {

  public static final int MAX_IMAGES_PER_VARIANT = 8;

  private final ProductImageRepository productImageRepository;
  private final ImageProperties imageProperties;
  private final ApplicationEventPublisher eventPublisher;

  public ImageService(
      ProductImageRepository productImageRepository,
      ImageProperties imageProperties,
      ApplicationEventPublisher eventPublisher) {
    this.productImageRepository = productImageRepository;
    this.imageProperties = imageProperties;
    this.eventPublisher = eventPublisher;
  }

  /** Those of the given variants that have at least one image with alt text. */
  @Transactional(readOnly = true)
  public Set<UUID> variantsWithDescribedImage(Set<UUID> variantIds) {
    return productImageRepository.findVariantsWithAltText(variantIds);
  }

  /** The photos of each variant, the primary one first. Variants without photos are left out. */
  @Transactional(readOnly = true)
  public Map<UUID, List<Photo>> photosOf(Set<UUID> variantIds) {
    return productImageRepository.findInDisplayOrder(variantIds).stream()
        .collect(
            Collectors.groupingBy(
                ProductImage::variantId, Collectors.mapping(this::toPhoto, Collectors.toList())));
  }

  /** Like {@link #photosOf}, with what admins need to change them. */
  @Transactional(readOnly = true)
  public Map<UUID, List<ImageDetails>> imagesOf(Set<UUID> variantIds) {
    return productImageRepository.findInDisplayOrder(variantIds).stream()
        .collect(
            Collectors.groupingBy(
                ProductImage::variantId, Collectors.mapping(this::toDetails, Collectors.toList())));
  }

  /** The image that uses a stored file. */
  @Transactional(readOnly = true)
  public Optional<ImageDetails> findByStorageKey(String storageKey) {
    return productImageRepository.findByFileStorageKey(storageKey).map(this::toDetails);
  }

  /**
   * Checks that a variant can have one more image.
   *
   * @throws TooManyImagesException if it cannot
   */
  @Transactional(readOnly = true)
  public void requireRoom(UUID variantId) {
    if (productImageRepository.countByVariantId(variantId) >= MAX_IMAGES_PER_VARIANT) {
      throw new TooManyImagesException();
    }
  }

  /** Adds an image after the others. The first one of a variant is its primary image. */
  @Transactional(propagation = Propagation.MANDATORY)
  public ImageDetails add(UUID variantId, StoredFile file, String altText, ImageLabel label) {
    requireRoom(variantId);
    List<ProductImage> others = imagesOf(variantId);
    int position = others.stream().mapToInt(ProductImage::sortOrder).max().orElse(0) + 1;
    ProductImage image = new ProductImage(variantId, file, altText, label, position);
    if (others.isEmpty()) {
      image.makePrimary();
    }
    return toDetails(productImageRepository.save(image));
  }

  /**
   * One image of a variant.
   *
   * @throws ImageNotFoundException if the variant has no such image
   */
  @Transactional(readOnly = true)
  public ImageDetails get(UUID variantId, UUID imageId) {
    return toDetails(find(imagesOf(variantId), imageId));
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void describe(UUID variantId, UUID imageId, String altText) {
    find(imagesOf(variantId), imageId).describe(altText);
  }

  /** Null removes the label. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void relabel(UUID variantId, UUID imageId, ImageLabel label) {
    find(imagesOf(variantId), imageId).relabel(label);
  }

  /** Makes an image the primary one, in place of the one that was. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void makePrimary(UUID variantId, UUID imageId) {
    List<ProductImage> images = imagesOf(variantId);
    ProductImage chosen = find(images, imageId);
    if (chosen.isPrimary()) {
      return;
    }
    images.forEach(ProductImage::makeSecondary);
    // The database allows one primary image at any moment, so the old one must give way first.
    productImageRepository.flush();
    chosen.makePrimary();
  }

  /**
   * Puts the images of a variant in the given order. The primary one is still shown first.
   *
   * @return the order before
   * @throws InvalidFieldException if {@code imageIds} is not every image exactly once
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public List<UUID> reorder(UUID variantId, List<UUID> imageIds) {
    List<ProductImage> images = productImageRepository.findByPosition(variantId);
    List<UUID> before = images.stream().map(ProductImage::id).toList();
    if (imageIds.size() != before.size() || !new HashSet<>(imageIds).equals(Set.copyOf(before))) {
      throw new InvalidFieldException(
          "imageIds", "must hold every photo of this colour exactly once");
    }
    int position = 1;
    for (UUID imageId : imageIds) {
      find(images, imageId).moveTo(position);
      position++;
    }
    return before;
  }

  /** Deletes an image, and its file after commit. The next image takes over as the primary one. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void delete(UUID variantId, UUID imageId) {
    List<ProductImage> images = imagesOf(variantId);
    ProductImage image = find(images, imageId);
    productImageRepository.delete(image);
    productImageRepository.flush();
    if (image.isPrimary()) {
      images.stream()
          .filter(other -> !other.id().equals(imageId))
          .findFirst()
          .ifPresent(ProductImage::makePrimary);
    }
    eventPublisher.publishEvent(new ImagesDeleted(List.of(image.file().storageKey())));
  }

  /** Called inside the transaction that deletes the variant. The files go after commit. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void deleteAllOfVariant(UUID variantId) {
    List<String> storageKeys =
        imagesOf(variantId).stream().map(image -> image.file().storageKey()).toList();
    productImageRepository.deleteByVariantId(variantId);
    eventPublisher.publishEvent(new ImagesDeleted(storageKeys));
  }

  private List<ProductImage> imagesOf(UUID variantId) {
    return productImageRepository.findInDisplayOrder(Set.of(variantId));
  }

  private static ProductImage find(List<ProductImage> images, UUID imageId) {
    return images.stream()
        .filter(image -> image.id().equals(imageId))
        .findFirst()
        .orElseThrow(ImageNotFoundException::new);
  }

  private Photo toPhoto(ProductImage image) {
    StoredFile file = image.file();
    return new Photo(
        imageProperties.urlOf(file.storageKey()),
        file.width(),
        file.height(),
        image.altText(),
        image.label());
  }

  private ImageDetails toDetails(ProductImage image) {
    StoredFile file = image.file();
    return new ImageDetails(
        image.id(),
        image.variantId(),
        file.storageKey(),
        imageProperties.urlOf(file.storageKey()),
        file.width(),
        file.height(),
        image.altText(),
        image.label(),
        image.isPrimary());
  }
}
