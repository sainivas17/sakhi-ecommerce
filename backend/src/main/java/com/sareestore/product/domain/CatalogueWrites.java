package com.sareestore.product.domain;

import com.sareestore.product.persistence.ProductRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Sends pending changes to the database, which has the last word on what must be unique. This
 * catches a code taken by another request after it was checked.
 */
@Component
class CatalogueWrites {

  private static final String PRODUCT_CODE_CONSTRAINT = "product_code_key";
  private static final String VARIANT_CODE_CONSTRAINT = "product_variant_code_key";
  private static final String SLUG_CONSTRAINT = "product_slug_key";

  private final ProductRepository productRepository;

  CatalogueWrites(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  /** Afterwards the entities have their new versions. */
  void flush() {
    try {
      productRepository.flush();
    } catch (DataIntegrityViolationException exception) {
      throw translated(exception);
    }
  }

  private static RuntimeException translated(DataIntegrityViolationException exception) {
    if (!(exception.getCause() instanceof ConstraintViolationException violation)
        || violation.getConstraintName() == null) {
      return exception;
    }
    return switch (violation.getConstraintName()) {
      case PRODUCT_CODE_CONSTRAINT, VARIANT_CODE_CONSTRAINT ->
          withCause(CodeInUseException.takenMeanwhile(), exception);
      case SLUG_CONSTRAINT -> withCause(CodeInUseException.slug(), exception);
      default -> exception;
    };
  }

  private static RuntimeException withCause(RuntimeException failure, Throwable cause) {
    failure.initCause(cause);
    return failure;
  }
}
