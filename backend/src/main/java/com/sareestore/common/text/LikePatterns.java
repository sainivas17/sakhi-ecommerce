package com.sareestore.common.text;

/** Patterns for SQL LIKE. The characters it treats as wildcards match themselves. */
public final class LikePatterns {

  public static final char ESCAPE = '\\';

  private LikePatterns() {}

  /** Matches any text with {@code part} in it. */
  public static String containing(String part) {
    return "%" + part.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
  }
}
