package com.sareestore.product.persistence;

import com.sareestore.product.domain.ProductVariant;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/** Found by Spring Data through its name. */
class VariantVersionsImpl implements VariantVersions {

  private final EntityManager entityManager;

  VariantVersionsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public void raiseVersion(ProductVariant variant) {
    entityManager.lock(variant, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
  }
}
