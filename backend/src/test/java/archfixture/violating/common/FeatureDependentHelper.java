package archfixture.violating.common;

import archfixture.violating.product.domain.Product;
import java.util.UUID;

/** Violation: common code depending on a feature. */
public final class FeatureDependentHelper {

  private FeatureDependentHelper() {}

  public static UUID idOf(Product product) {
    return product.id();
  }
}
