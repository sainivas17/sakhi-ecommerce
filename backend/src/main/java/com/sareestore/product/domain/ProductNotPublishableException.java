package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;
import com.sareestore.common.error.FieldViolation;
import java.util.List;
import java.util.Map;

/** Something a published product needs is missing. The response lists all of it. */
public class ProductNotPublishableException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private final transient List<FieldViolation> missing;

  private ProductNotPublishableException(String clientSafeMessage, List<FieldViolation> missing) {
    super(ErrorCode.PRODUCT_NOT_PUBLISHABLE, clientSafeMessage);
    this.missing = List.copyOf(missing);
  }

  static ProductNotPublishableException onPublish(List<FieldViolation> missing) {
    return new ProductNotPublishableException(
        "This saree cannot be published yet. Something is missing.", missing);
  }

  static ProductNotPublishableException onEdit(List<FieldViolation> missing) {
    return new ProductNotPublishableException(
        "Shoppers can see this saree, so it must stay complete. Unpublish it first.", missing);
  }

  @Override
  public Map<String, Object> problemProperties() {
    return Map.of("errors", missing);
  }
}
