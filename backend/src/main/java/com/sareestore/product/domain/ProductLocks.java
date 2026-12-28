package com.sareestore.product.domain;

import com.sareestore.product.persistence.ProductRepository;
import com.sareestore.product.persistence.ProductVariantRepository;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one way to load a product or variant in order to change it. Locks the product row first and
 * then its variant rows by id, so two changes wait for each other and never deadlock (SPEC §5.3).
 *
 * <p>Call it before anything else loads the same rows in the transaction. Otherwise the values may
 * be older than the lock.
 */
@Component
class ProductLocks {

  private final ProductRepository productRepository;
  private final ProductVariantRepository productVariantRepository;

  ProductLocks(
      ProductRepository productRepository, ProductVariantRepository productVariantRepository) {
    this.productRepository = productRepository;
    this.productVariantRepository = productVariantRepository;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public ProductWithVariants lock(UUID productId) {
    Product product =
        productRepository.findAndLockById(productId).orElseThrow(ProductNotFoundException::new);
    productVariantRepository.findAndLockByProductId(productId);
    // Load the lists into the locked rows. A locking query cannot join them.
    productRepository.findWithOccasions(Set.of(productId));
    return new ProductWithVariants(
        product, productVariantRepository.findWithColours(Set.of(productId)));
  }

  /** Locks the product of a variant, and all its variants. */
  @Transactional(propagation = Propagation.MANDATORY)
  public ProductWithVariants lockByVariant(UUID variantId) {
    UUID productId =
        productVariantRepository
            .findProductId(variantId)
            .orElseThrow(VariantNotFoundException::new);
    return lock(productId);
  }
}
