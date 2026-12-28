package com.sareestore.product.persistence;

import com.sareestore.product.domain.ProductVariant;

/** The part of {@link ProductVariantRepository} that Spring Data cannot write itself. */
interface VariantVersions {

  /** Raises the version of a variant that has no other change. */
  void raiseVersion(ProductVariant variant);
}
