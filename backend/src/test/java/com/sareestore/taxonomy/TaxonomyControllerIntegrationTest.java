package com.sareestore.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.QueryCounter;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import com.sareestore.taxonomy.persistence.TermRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** The storefront's filter values, without signing in (SPEC §7.2). */
class TaxonomyControllerIntegrationTest extends AbstractPersistenceTest {

  private static final String PATH = "/api/v1/taxonomy";

  private final MockMvc mockMvc;
  private final TermRepository termRepository;
  private final QueryCounter queryCounter;

  @Autowired
  TaxonomyControllerIntegrationTest(
      EntityManager entityManager,
      MockMvc mockMvc,
      TermRepository termRepository,
      EntityManagerFactory entityManagerFactory) {
    super(entityManager);
    this.mockMvc = mockMvc;
    this.termRepository = termRepository;
    this.queryCounter = new QueryCounter(entityManagerFactory);
  }

  /** The strict comparison also proves that sale labels, care and ids are left out. */
  @Test
  void taxonomy_groupsTheFilterTermsAndLeavesOutSaleLabelsAndCare() throws Exception {
    save(new Term(TermType.CATEGORY, "Silk", "silk", 1, null));
    save(new Term(TermType.FABRIC, "Georgette", "georgette", 1, null));
    save(new Term(TermType.COLOUR, "Red", "red", 1, "#B3202A"));
    save(new Term(TermType.OCCASION, "Wedding", "wedding", 1, null));
    save(new Term(TermType.SALE_LABEL, "Festive offer", "festive-offer", 1, null));
    save(new Term(TermType.CARE, "Dry clean only", "dry-clean-only", 1, null));

    mockMvc
        .perform(get(PATH))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {
                      "categories": [{"slug": "silk", "name": "Silk"}],
                      "fabrics": [{"slug": "georgette", "name": "Georgette"}],
                      "colours": [{"slug": "red", "name": "Red", "hex": "#B3202A"}],
                      "occasions": [{"slug": "wedding", "name": "Wedding"}]
                    }
                    """,
                    JsonCompareMode.STRICT));
  }

  @Test
  void taxonomy_listsTermsInTheOwnersOrder() throws Exception {
    save(new Term(TermType.CATEGORY, "Cotton", "cotton", 2, null));
    save(new Term(TermType.CATEGORY, "Silk", "silk", 1, null));

    mockMvc
        .perform(get(PATH))
        .andExpect(jsonPath("$.categories[*].slug", contains("silk", "cotton")));
  }

  @Test
  void taxonomy_leavesOutTermsThatAreOff() throws Exception {
    Term silk = new Term(TermType.CATEGORY, "Silk", "silk", 1, null);
    silk.edit("Silk", false, null);
    save(silk);

    mockMvc.perform(get(PATH)).andExpect(jsonPath("$.categories", empty()));
  }

  @Test
  void taxonomy_usesOneQuery() throws Exception {
    save(new Term(TermType.CATEGORY, "Silk", "silk", 1, null));
    save(new Term(TermType.FABRIC, "Georgette", "georgette", 1, null));

    long queries =
        queryCounter.countDuring(() -> mockMvc.perform(get(PATH)).andExpect(status().isOk()));

    assertThat(queries).isEqualTo(1);
  }

  private void save(Term term) {
    termRepository.save(term);
    flushAndClear();
  }
}
