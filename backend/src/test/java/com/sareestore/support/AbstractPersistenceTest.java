package com.sareestore.support;

import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;

/** Base class for repository tests. Each test runs in a transaction that is rolled back. */
@Transactional
public abstract class AbstractPersistenceTest extends AbstractIntegrationTest {

  protected final EntityManager entityManager;

  protected AbstractPersistenceTest(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  /** Writes pending changes and forgets loaded entities, so the next read comes from Postgres. */
  protected void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
