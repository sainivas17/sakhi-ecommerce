package com.sareestore.product.domain;

import com.sareestore.common.error.ApplicationException;
import com.sareestore.common.error.ErrorCode;
import java.util.Map;

/** The admin saw another count than the one stored now. The response says what it is. */
public class StockCountChangedException extends ApplicationException {

  private static final long serialVersionUID = 1L;

  private final int stockOnHand;

  public StockCountChangedException(int stockOnHand) {
    super(
        ErrorCode.CONFLICT,
        "The stock changed since you loaded it. There are now %d pieces.".formatted(stockOnHand));
    this.stockOnHand = stockOnHand;
  }

  @Override
  public Map<String, Object> problemProperties() {
    return Map.of("stockOnHand", stockOnHand);
  }
}
