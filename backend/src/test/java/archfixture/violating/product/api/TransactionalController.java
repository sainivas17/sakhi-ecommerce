package archfixture.violating.product.api;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

/** Violation: a transaction started in a controller. */
@RestController
public class TransactionalController {

  @Transactional
  public ProductResponse count() {
    return new ProductResponse(0);
  }
}
