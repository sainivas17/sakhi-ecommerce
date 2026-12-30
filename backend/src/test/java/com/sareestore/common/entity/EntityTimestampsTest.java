package com.sareestore.common.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductDetails;
import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.MutableClock;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import com.sareestore.taxonomy.persistence.TermRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EntityTimestampsTest extends AbstractPersistenceTest {

  private final TermRepository termRepository;
  private final MutableClock mutableClock;

  @Autowired
  EntityTimestampsTest(
      EntityManager entityManager, TermRepository termRepository, MutableClock mutableClock) {
    super(entityManager);
    this.termRepository = termRepository;
    this.mutableClock = mutableClock;
  }

  @Test
  void save_setsBothTimestampsFromTheClock() {
    Term term = termRepository.save(new Term(TermType.FABRIC, "Silk", "silk", 1, null));
    flushAndClear();

    Term reloaded = termRepository.findById(term.id()).orElseThrow();

    assertThat(reloaded.createdAt()).isEqualTo(mutableClock.instant());
    assertThat(reloaded.updatedAt()).isEqualTo(mutableClock.instant());
  }

  @Test
  void update_movesOnlyTheUpdatedTimestamp() {
    Instant createdAt = mutableClock.instant();
    Product product = new Product("SR-1", details("Before"));
    entityManager.persist(product);
    flushAndClear();
    mutableClock.advance(Duration.ofHours(2));

    entityManager.find(Product.class, product.id()).edit("SR-1", details("After"));
    flushAndClear();

    Product reloaded = entityManager.find(Product.class, product.id());
    assertThat(reloaded.createdAt()).isEqualTo(createdAt);
    assertThat(reloaded.updatedAt()).isEqualTo(createdAt.plus(Duration.ofHours(2)));
  }

  private static ProductDetails details(String name) {
    return new ProductDetails(
        name, null, null, null, Set.of(), null, false, null, null, null, false);
  }
}
