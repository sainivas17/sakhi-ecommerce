package archfixture.violating.product.domain;

import archfixture.violating.product.persistence.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;

/** Violation: field injection instead of constructor injection. */
public class FieldInjectedService {

  @Autowired private ProductRepository productRepository;

  public long count() {
    return productRepository.count();
  }
}
