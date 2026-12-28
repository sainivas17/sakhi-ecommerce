package com.sareestore.common.text;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Turns a name into the part of a URL that stands for it, such as "Red & gold" to "red-gold". */
public final class Slugs {

  private static final Pattern ACCENTS = Pattern.compile("[\\u0300-\\u036f]");
  private static final Pattern OTHER_CHARACTERS = Pattern.compile("[^a-z0-9]+");
  private static final Pattern OUTER_HYPHENS = Pattern.compile("^-|-$");

  private Slugs() {}

  /** Empty when the name has no Latin letters or digits. */
  public static String from(String name) {
    String decomposed = Normalizer.normalize(name, Normalizer.Form.NFD);
    String plain = ACCENTS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    String hyphenated = OTHER_CHARACTERS.matcher(plain).replaceAll("-");
    return OUTER_HYPHENS.matcher(hyphenated).replaceAll("");
  }
}
