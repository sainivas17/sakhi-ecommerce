package com.sareestore.common.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import com.sareestore.taxonomy.persistence.TermRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.EntityType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EntityIdsTest extends AbstractPersistenceTest {

  private static final int TIME_ORDERED_VERSION = 7;

  private final TermRepository termRepository;

  @Autowired
  EntityIdsTest(EntityManager entityManager, TermRepository termRepository) {
    super(entityManager);
    this.termRepository = termRepository;
  }

  @Test
  void save_givesTheEntityAVersion7Id() {
    Term term = termRepository.save(new Term(TermType.FABRIC, "Silk", "silk", 1, null));

    assertThat(term.id().version()).isEqualTo(TIME_ORDERED_VERSION);
  }

  @Test
  void everyEntity_takesItsIdFromTheBaseEntity() {
    assertThat(entityManager.getMetamodel().getEntities())
        .isNotEmpty()
        .extracting(EntityType::getJavaType)
        .allSatisfy(type -> assertThat(type).isAssignableTo(BaseEntity.class));
  }
}
