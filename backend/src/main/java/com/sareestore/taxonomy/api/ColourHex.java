package com.sareestore.taxonomy.api;

/** The format of a swatch colour, such as {@code #B3202A}. */
final class ColourHex {

  static final String PATTERN = "#[0-9A-Fa-f]{6}";
  static final String MESSAGE = "must look like #B3202A";

  private ColourHex() {}
}
