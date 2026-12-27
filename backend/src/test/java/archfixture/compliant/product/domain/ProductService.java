package archfixture.compliant.product.domain;

import archfixture.compliant.product.persistence.ProductRepository;
import java.time.Clock;
import java.time.Instant;

public class ProductService {

  private final ProductRepository productRepository;
  private final Clock clock;

  public ProductService(ProductRepository productRepository, Clock clock) {
    this.productRepository = productRepository;
    this.clock = clock;
  }

  public long countProducts() {
    return productRepository.count();
  }

  public Instant countedAt() {
    return Instant.now(clock);
  }
}
