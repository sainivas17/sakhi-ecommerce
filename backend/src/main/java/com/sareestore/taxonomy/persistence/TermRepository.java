package com.sareestore.taxonomy.persistence;

import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface TermRepository extends Repository<Term, UUID> {

  Term save(Term entity);

  void delete(Term entity);

  void flush();

  Optional<Term> findById(UUID id);

  Optional<Term> findByTypeAndSlug(TermType type, String slug);

  List<Term> findByIdIn(Collection<UUID> ids);

  List<Term> findByTypeInAndSlugIn(Collection<TermType> types, Collection<String> slugs);

  List<Term> findAll(Specification<Term> specification);

  Page<Term> findAll(Specification<Term> specification, Pageable pageable);

  @Query(
      """
      select term from Term term
      where term.active and term.type in :types
      order by term.sortOrder, term.name, term.id
      """)
  List<Term> findActiveByTypeIn(Collection<TermType> types);

  /** Zero when the type has no terms. */
  @Query("select coalesce(max(term.sortOrder), 0) from Term term where term.type = :type")
  int highestSortOrder(TermType type);

  /** Locked until the transaction ends, so the audit log gets the true old values. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select term from Term term where term.id = :id")
  Optional<Term> findAndLockById(UUID id);

  /** Locked in a fixed order, so two reorders at once wait for each other instead of failing. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select term from Term term where term.type = :type order by term.id")
  List<Term> findAndLockByType(TermType type);
}
