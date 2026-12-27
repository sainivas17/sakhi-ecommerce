package archfixture.violating.order.domain;

import archfixture.violating.product.persistence.ProductRepository;

/** Violation: one feature using another feature's repository. */
public class CrossFeatureService {

  private final ProductRepository productRepository;

  public CrossFeatureService(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  public long countProducts() {
    return productRepository.count();
  }
}
