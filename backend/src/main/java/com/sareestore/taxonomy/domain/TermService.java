package com.sareestore.taxonomy.domain;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.common.text.Slugs;
import com.sareestore.taxonomy.persistence.TermRepository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin-managed lists (SPEC §7.3, Taxonomy). Every change is recorded in the audit log. */
@Service
public class TermService {

  static final String AUDIT_ENTITY_TYPE = "TERM";
  static final String CREATED = "TERM_CREATED";
  static final String UPDATED = "TERM_UPDATED";
  static final String REORDERED = "TERMS_REORDERED";
  static final String DELETED = "TERM_DELETED";

  private static final String SLUG_CONSTRAINT = "term_type_slug_key";

  private static final Sort LIST_ORDER = Sort.by("type", "sortOrder", "name", "id");

  private static final Comparator<Term> ORDER_WITHIN_TYPE =
      Comparator.comparingInt(Term::sortOrder).thenComparing(Term::name).thenComparing(Term::id);

  private final TermRepository termRepository;
  private final AuditService auditService;

  public TermService(TermRepository termRepository, AuditService auditService) {
    this.termRepository = termRepository;
    this.auditService = auditService;
  }

  @Transactional(readOnly = true)
  public Page<Term> list(TermFilter filter, int page, int size) {
    return termRepository.findAll(filter.toSpecification(), PageRequest.of(page, size, LIST_ORDER));
  }

  /** The active terms shoppers can filter by, in the order the owner gave them. */
  @Transactional(readOnly = true)
  public List<Term> activeFilterTerms() {
    return termRepository.findActiveByTypeIn(TermType.FILTERS);
  }

  /** What other features need to know about the terms they point to. Unknown ids are left out. */
  @Transactional(readOnly = true)
  public Map<UUID, TermReference> references(Set<UUID> termIds) {
    if (termIds.isEmpty()) {
      return Map.of();
    }
    return termRepository.findByIdIn(termIds).stream()
        .map(TermReference::from)
        .collect(Collectors.toMap(TermReference::id, Function.identity()));
  }

  /** Adds an active term at the end of its list. */
  @Transactional
  public Term create(UUID adminUserId, TermType type, String name, String colourHex) {
    String cleanName = name.strip();
    String slug = slugFor(cleanName);
    termRepository
        .findByTypeAndSlug(type, slug)
        .ifPresent(existing -> {
          throw TermAlreadyExistsException.of(existing);
        });
    int position = termRepository.highestSortOrder(type) + 1;
    Term term = save(new Term(type, cleanName, slug, position, colourHex));
    auditService.recordCreation(
        adminUserId, CREATED, AUDIT_ENTITY_TYPE, term.id(), snapshotOf(term));
    return term;
  }

  @Transactional
  public Term update(UUID adminUserId, UUID termId, String name, boolean active, String colourHex) {
    Term term = lock(termId);
    Map<String, Object> before = snapshotOf(term);
    term.edit(name.strip(), active, colourHex);
    Map<String, Object> after = snapshotOf(term);
    if (!after.equals(before)) {
      auditService.recordChange(adminUserId, UPDATED, AUDIT_ENTITY_TYPE, termId, before, after);
    }
    return term;
  }

  /**
   * Puts every term of a type in the given order.
   *
   * @throws InvalidFieldException if {@code termIds} is not every term of the type exactly once
   */
  @Transactional
  public void reorder(UUID adminUserId, TermType type, List<UUID> termIds) {
    List<Term> terms = termRepository.findAndLockByType(type);
    List<UUID> before = terms.stream().sorted(ORDER_WITHIN_TYPE).map(Term::id).toList();
    if (termIds.size() != before.size() || !new HashSet<>(termIds).equals(Set.copyOf(before))) {
      throw new InvalidFieldException("termIds", "must hold every term of this type exactly once");
    }
    if (termIds.equals(before)) {
      return;
    }
    Map<UUID, Term> termsById =
        terms.stream().collect(Collectors.toMap(Term::id, Function.identity()));
    int position = 1;
    for (UUID termId : termIds) {
      termsById.get(termId).moveTo(position);
      position++;
    }
    auditService.recordListChange(
        adminUserId, REORDERED, AUDIT_ENTITY_TYPE, orderOf(type, before), orderOf(type, termIds));
  }

  /**
   * The database's foreign keys decide whether the term is in use, so a saree that starts using it
   * at the same moment is not missed.
   */
  @Transactional
  public void delete(UUID adminUserId, UUID termId) {
    Term term = lock(termId);
    Map<String, Object> before = snapshotOf(term);
    try {
      termRepository.delete(term);
      termRepository.flush();
    } catch (DataIntegrityViolationException exception) {
      throw withCause(new TermInUseException(), exception);
    }
    auditService.recordDeletion(adminUserId, DELETED, AUDIT_ENTITY_TYPE, termId, before);
  }

  private static String slugFor(String name) {
    String slug = Slugs.from(name);
    if (slug.isEmpty()) {
      throw new InvalidFieldException("name", "must have at least one English letter or digit");
    }
    return slug;
  }

  private Term save(Term term) {
    try {
      Term saved = termRepository.save(term);
      termRepository.flush();
      return saved;
    } catch (DataIntegrityViolationException exception) {
      if (exception.getCause() instanceof ConstraintViolationException violation
          && SLUG_CONSTRAINT.equals(violation.getConstraintName())) {
        throw withCause(TermAlreadyExistsException.addedMeanwhile(), exception);
      }
      throw exception;
    }
  }

  private Term lock(UUID termId) {
    return termRepository.findAndLockById(termId).orElseThrow(TermNotFoundException::new);
  }

  private static <E extends RuntimeException> E withCause(E failure, Throwable cause) {
    failure.initCause(cause);
    return failure;
  }

  private static Map<String, Object> snapshotOf(Term term) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("type", term.type().name());
    values.put("name", term.name());
    values.put("slug", term.slug());
    values.put("sortOrder", term.sortOrder());
    values.put("isActive", term.isActive());
    if (term.colourHex() != null) {
      values.put("colourHex", term.colourHex());
    }
    return values;
  }

  private static Map<String, Object> orderOf(TermType type, List<UUID> termIds) {
    return Map.of("type", type.name(), "termIds", termIds.stream().map(UUID::toString).toList());
  }
}
