package archfixture.violating.product.domain;

import archfixture.violating.product.api.ProductResponse;

/** Violation: the domain layer depending on an API DTO. */
public class ApiDependentService {

  public ProductResponse count() {
    return new ProductResponse(0);
  }
}
