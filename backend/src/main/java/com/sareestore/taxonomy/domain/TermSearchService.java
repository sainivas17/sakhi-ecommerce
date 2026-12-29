package com.sareestore.taxonomy.domain;

import com.sareestore.common.text.LikePatterns;
import com.sareestore.taxonomy.persistence.TermRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds the filter terms that shoppers ask for by slug or by name. Includes terms that are turned
 * off, because sarees that already use one keep showing it (SPEC §6, term).
 */
@Service
public class TermSearchService {

  private final TermRepository termRepository;

  public TermSearchService(TermRepository termRepository) {
    this.termRepository = termRepository;
  }

  /** The ids of the terms with these slugs. Unknown slugs are left out, but every type is a key. */
  @Transactional(readOnly = true)
  public Map<TermType, Set<UUID>> idsBySlug(Map<TermType, Set<String>> slugsByType) {
    Set<String> slugs =
        slugsByType.values().stream()
            .flatMap(Collection::stream)
            .collect(Collectors.toUnmodifiableSet());
    List<Term> terms =
        slugs.isEmpty()
            ? List.of()
            : termRepository.findByTypeInAndSlugIn(slugsByType.keySet(), slugs);
    Map<TermType, Set<UUID>> ids = new HashMap<>();
    slugsByType.forEach((type, wanted) ->
        ids.put(
            type,
            terms.stream()
                .filter(term -> term.type() == type && wanted.contains(term.slug()))
                .map(Term::id)
                .collect(Collectors.toUnmodifiableSet())));
    return ids;
  }

  /** For each word, the ids of the filter terms with it somewhere in their name, in any case. */
  @Transactional(readOnly = true)
  public Map<String, Set<UUID>> filterTermIdsByNamePart(Set<String> words) {
    if (words.isEmpty()) {
      return Map.of();
    }
    List<Term> terms = termRepository.findAll(filterTermWithAnyOf(words));
    Map<String, Set<UUID>> ids = new HashMap<>();
    for (String word : words) {
      String lowerCaseWord = word.toLowerCase(Locale.ROOT);
      ids.put(
          word,
          terms.stream()
              .filter(term -> term.name().toLowerCase(Locale.ROOT).contains(lowerCaseWord))
              .map(Term::id)
              .collect(Collectors.toUnmodifiableSet()));
    }
    return ids;
  }

  private static Specification<Term> filterTermWithAnyOf(Set<String> words) {
    return (term, query, builder) ->
        builder.and(
            term.get("type").in(TermType.FILTERS),
            builder.or(
                words.stream()
                    .map(word ->
                        builder.like(
                            builder.lower(term.get("name")),
                            LikePatterns.containing(word.toLowerCase(Locale.ROOT)),
                            LikePatterns.ESCAPE))
                    .toArray(Predicate[]::new)));
  }
}
