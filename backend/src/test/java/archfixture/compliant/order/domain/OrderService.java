package archfixture.compliant.order.domain;

import archfixture.compliant.product.domain.ProductService;

/** Allowed: one feature calling another feature's service. */
public class OrderService {

  private final ProductService productService;

  public OrderService(ProductService productService) {
    this.productService = productService;
  }

  public boolean catalogueIsEmpty() {
    return productService.countProducts() == 0;
  }
}
