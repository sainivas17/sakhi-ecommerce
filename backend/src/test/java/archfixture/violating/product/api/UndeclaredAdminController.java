package archfixture.violating.product.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Violation: an admin endpoint that does not say who may call it. */
@RestController
@RequestMapping("/api/v1/admin/products")
public class UndeclaredAdminController {

  @GetMapping
  public String list() {
    return "";
  }
}
