package archfixture.compliant.product.api;

import archfixture.compliant.product.domain.ProductService;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProductController {

  private final ProductService productService;

  public ProductController(ProductService productService) {
    this.productService = productService;
  }

  public ProductCountResponse count() {
    return new ProductCountResponse(productService.countProducts());
  }
}
