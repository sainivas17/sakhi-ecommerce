package archfixture.compliant.product.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** An admin endpoint that declares who may call it. */
@RestController
@RequestMapping("/api/v1/admin/products")
public class AdminProductController {

  @PreAuthorize("hasRole('OWNER')")
  @GetMapping
  public String list() {
    return "";
  }
}
