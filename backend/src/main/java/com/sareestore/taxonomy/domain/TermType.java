package com.sareestore.taxonomy.domain;

import java.util.Set;

/** The kinds of term an admin manages. */
public enum TermType {
  CATEGORY,
  FABRIC,
  COLOUR,
  OCCASION,
  SALE_LABEL,
  CARE;

  /** The types shoppers can filter by. The others are only shown on a saree. */
  public static final Set<TermType> FILTERS = Set.of(CATEGORY, FABRIC, COLOUR, OCCASION);
}
