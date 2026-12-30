package com.sareestore.common.validation;

/** The format of a colour that is drawn on screen, such as {@code #B3202A}. */
public final class ColourHex {

  public static final String PATTERN = "#[0-9A-Fa-f]{6}";
  public static final String MESSAGE = "must look like #B3202A";

  private ColourHex() {}
}
