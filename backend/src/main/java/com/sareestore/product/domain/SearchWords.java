package com.sareestore.product.domain;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Splits what a shopper typed into the words that must all match. */
final class SearchWords {

  private static final Pattern SEPARATORS = Pattern.compile("[\\s,]+");

  /** Everything here is a saree, so these words say nothing about which one. */
  private static final Set<String> IGNORED = Set.of("saree", "sarees", "sari", "saris");

  private SearchWords() {}

  /** In lower case. An ignored word counts only when nothing else was typed. */
  static Set<String> in(String search) {
    if (search == null) {
      return Set.of();
    }
    Set<String> typed =
        Arrays.stream(SEPARATORS.split(search.toLowerCase(Locale.ROOT)))
            .filter(Predicate.not(String::isEmpty))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    Set<String> telling =
        typed.stream()
            .filter(Predicate.not(IGNORED::contains))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    return telling.isEmpty() ? typed : telling;
  }

  /** The words as codes would be written, because codes are always in upper case. */
  static Set<String> asCodes(Set<String> words) {
    return words.stream()
        .map(word -> word.toUpperCase(Locale.ROOT))
        .collect(Collectors.toUnmodifiableSet());
  }
}
