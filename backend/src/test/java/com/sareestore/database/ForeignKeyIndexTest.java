package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractPersistenceTest;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Every foreign key needs an index that starts with its columns (STANDARDS §2.5). Reads the
 * migrated database, so tables added later are covered without changing this test.
 */
class ForeignKeyIndexTest extends AbstractPersistenceTest {

  /**
   * Partial indexes do not count, because they cannot find every referencing row. Neither do
   * columns that an index only carries along ({@code include}).
   */
  private static final String UNINDEXED_FOREIGN_KEYS =
      """
      select format('%s (%s)', fk.conrelid::regclass, string_agg(col.attname, ', '
        order by array_position(fk.conkey, col.attnum)))
      from pg_constraint fk
      join pg_attribute col on col.attrelid = fk.conrelid and col.attnum = any (fk.conkey)
      where fk.contype = 'f'
        and fk.connamespace = current_schema()::regnamespace
        and not exists (
          select 1
          from pg_index idx
          join pg_class index_class on index_class.oid = idx.indexrelid
          join pg_am method on method.oid = index_class.relam and method.amname = 'btree'
          cross join lateral (
            select (idx.indkey::int2[])[0:cardinality(fk.conkey) - 1] as columns
          ) prefix
          where idx.indrelid = fk.conrelid
            and idx.indisvalid
            and idx.indpred is null
            and idx.indnkeyatts >= cardinality(fk.conkey)
            and prefix.columns @> fk.conkey
            and prefix.columns <@ fk.conkey)
      group by fk.oid, fk.conrelid
      order by 1
      """;

  private final JdbcTemplate jdbcTemplate;

  @Autowired
  ForeignKeyIndexTest(EntityManager entityManager, JdbcTemplate jdbcTemplate) {
    super(entityManager);
    this.jdbcTemplate = jdbcTemplate;
  }

  @Test
  void everyForeignKey_hasAnIndexStartingWithItsColumns() {
    assertThat(unindexedForeignKeys())
        .as("foreign keys without an index: add one in a new migration")
        .isEmpty();
  }

  @Test
  void foreignKeyWithoutAnIndex_isReported() {
    createReferencingTable();

    assertThat(unindexedForeignKeys()).containsExactly("fk_sample (term_id)");
  }

  @Test
  void foreignKeyWithOnlyAPartialIndex_isReported() {
    createReferencingTable();
    jdbcTemplate.execute("create index on fk_sample (term_id) where note is null");

    assertThat(unindexedForeignKeys()).containsExactly("fk_sample (term_id)");
  }

  @Test
  void foreignKeyThatIsNotTheFirstIndexColumn_isReported() {
    createReferencingTable();
    jdbcTemplate.execute("create index on fk_sample (note, term_id)");

    assertThat(unindexedForeignKeys()).containsExactly("fk_sample (term_id)");
  }

  @Test
  void foreignKeyThatIsTheFirstIndexColumn_isAccepted() {
    createReferencingTable();
    jdbcTemplate.execute("create index on fk_sample (term_id, note)");

    assertThat(unindexedForeignKeys()).isEmpty();
  }

  @Test
  void compositeForeignKeyWithOnlyItsFirstColumnIndexed_isReported() {
    createCompositeReferencingTable();
    jdbcTemplate.execute("create index on fk_pair (term_type) include (term_slug)");

    assertThat(unindexedForeignKeys()).containsExactly("fk_pair (term_type, term_slug)");
  }

  @Test
  void compositeForeignKeyWithEveryColumnIndexed_isAccepted() {
    createCompositeReferencingTable();
    jdbcTemplate.execute("create index on fk_pair (term_type, term_slug)");

    assertThat(unindexedForeignKeys()).isEmpty();
  }

  private void createCompositeReferencingTable() {
    jdbcTemplate.execute(
        """
        create table fk_pair (term_type text, term_slug text,
          foreign key (term_type, term_slug) references term (type, slug))
        """);
  }

  /** Rolled back with the test, like everything else in it. */
  private void createReferencingTable() {
    jdbcTemplate.execute("create table fk_sample (term_id uuid references term (id), note text)");
  }

  private List<String> unindexedForeignKeys() {
    return jdbcTemplate.queryForList(UNINDEXED_FOREIGN_KEYS, String.class);
  }
}
