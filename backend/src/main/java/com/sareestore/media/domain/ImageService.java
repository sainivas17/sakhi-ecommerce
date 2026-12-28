package com.sareestore.media.domain;

import com.sareestore.media.persistence.ProductImageRepository;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The photos of variants, for other features. */
@Service
public class ImageService {

  private final ProductImageRepository productImageRepository;

  public ImageService(ProductImageRepository productImageRepository) {
    this.productImageRepository = productImageRepository;
  }

  /** Those of the given variants that have at least one image with alt text. */
  @Transactional(readOnly = true)
  public Set<UUID> variantsWithDescribedImage(Set<UUID> variantIds) {
    return productImageRepository.findVariantsWithAltText(variantIds);
  }

  /** Called inside the transaction that deletes the variant. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void deleteAllOfVariant(UUID variantId) {
    productImageRepository.deleteByVariantId(variantId);
  }
}
