package com.sareestore.product.domain;

/** The orders shoppers can choose. Sold-out products come last in each (SPEC §7.2). */
public enum ProductSort {
  NEWEST,
  PRICE_ASC,
  PRICE_DESC
}
