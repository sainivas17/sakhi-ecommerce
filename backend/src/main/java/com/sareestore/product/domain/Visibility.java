package com.sareestore.product.domain;

/** Who can see a product. Set by an admin, unlike availability, which is derived from stock. */
public enum Visibility {
  DRAFT,
  PUBLISHED,
  ARCHIVED
}
