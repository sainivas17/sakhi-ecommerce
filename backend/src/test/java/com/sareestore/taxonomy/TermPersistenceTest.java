package com.sareestore.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import com.sareestore.taxonomy.persistence.TermRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TermPersistenceTest extends AbstractPersistenceTest {

  private final TermRepository termRepository;

  @Autowired
  TermPersistenceTest(EntityManager entityManager, TermRepository termRepository) {
    super(entityManager);
    this.termRepository = termRepository;
  }

  @Test
  void colour_whenSaved_isReloadedWithItsHexValue() {
    Term saved = termRepository.save(new Term(TermType.COLOUR, "Red", "red", 1, "#B3202A"));
    flushAndClear();

    Term reloaded = termRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.type()).isEqualTo(TermType.COLOUR);
    assertThat(reloaded.name()).isEqualTo("Red");
    assertThat(reloaded.slug()).isEqualTo("red");
    assertThat(reloaded.sortOrder()).isEqualTo(1);
    assertThat(reloaded.colourHex()).isEqualTo("#B3202A");
    assertThat(reloaded.isActive()).isTrue();
  }

  @Test
  void category_hasNoHexValue() {
    Term saved = termRepository.save(new Term(TermType.CATEGORY, "Silk", "silk", 1, null));
    flushAndClear();

    assertThat(termRepository.findById(saved.id()).orElseThrow().colourHex()).isNull();
  }
}
