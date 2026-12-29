package com.sareestore.media.domain;

import com.sareestore.media.persistence.ProductImageRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The photos of variants, for other features. */
@Service
public class ImageService {

  private final ProductImageRepository productImageRepository;
  private final ImageProperties imageProperties;

  public ImageService(
      ProductImageRepository productImageRepository, ImageProperties imageProperties) {
    this.productImageRepository = productImageRepository;
    this.imageProperties = imageProperties;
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

  private Photo toPhoto(ProductImage image) {
    StoredFile file = image.file();
    return new Photo(
        imageProperties.urlOf(file.storageKey()), file.width(), file.height(), image.altText());
  }

  /** Called inside the transaction that deletes the variant. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void deleteAllOfVariant(UUID variantId) {
    productImageRepository.deleteByVariantId(variantId);
  }
}
