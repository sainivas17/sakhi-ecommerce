package archfixture.violating.product.api;

import archfixture.violating.product.persistence.ProductRepository;
import org.springframework.web.bind.annotation.RestController;

/** Violation: a controller using a repository directly. */
@RestController
public class RepositoryUsingController {

  private final ProductRepository productRepository;

  public RepositoryUsingController(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  public ProductResponse count() {
    return new ProductResponse(productRepository.count());
  }
}
