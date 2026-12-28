package com.sareestore.taxonomy.persistence;

import com.sareestore.taxonomy.domain.Term;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface TermRepository extends Repository<Term, UUID> {

  Term save(Term entity);

  Optional<Term> findById(UUID id);
}
