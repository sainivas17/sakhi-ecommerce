package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.common.text.Slugs;
import com.sareestore.support.AbstractIntegrationTest;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** V4 turns the typed sale labels and care instructions into terms, in a schema of its own. */
class SaleLabelAndCareMigrationTest extends AbstractIntegrationTest {

  private static final String SCHEMA = "term_migration_test";
  private static final String VERSION_BEFORE = "3";
  private static final String VERSION_UNDER_TEST = "4";

  private final JdbcTemplate jdbcTemplate;
  private final DataSource dataSource;

  private UUID colourId;

  @Autowired
  SaleLabelAndCareMigrationTest(JdbcTemplate jdbcTemplate, DataSource dataSource) {
    this.jdbcTemplate = jdbcTemplate;
    this.dataSource = dataSource;
  }

  @BeforeEach
  void migrateToTheVersionBefore() {
    migrateTo(VERSION_BEFORE);
    colourId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into term_migration_test.term
          (id, type, name, slug, colour_hex, created_at, updated_at)
        values (?, 'COLOUR', 'Red', 'red', '#B3202A', now(), now())
        """,
        colourId);
  }

  @AfterEach
  void dropSchema() {
    jdbcTemplate.execute("drop schema if exists " + SCHEMA + " cascade");
  }

  @Test
  void careInstructions_becomeACareTermTheProductPointsTo() {
    UUID productId = insertProduct("SR-1", "Dry clean only.");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(careOf(productId)).isEqualTo("CARE|Dry clean only.|dry-clean-only|true");
  }

  @Test
  void saleLabel_becomesASaleLabelTermTheVariantPointsTo() {
    UUID variantId = insertVariant(insertProduct("SR-1", null), "Festive offer");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(saleLabelOf(variantId)).isEqualTo("SALE_LABEL|Festive offer|festive-offer|true");
  }

  @Test
  void repeatedText_becomesOneTerm() {
    UUID first = insertProduct("SR-1", "Dry clean only.");
    UUID second = insertProduct("SR-2", "  Dry clean only.\n");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(careNames()).containsExactly("Dry clean only.");
    assertThat(careOf(first)).isEqualTo(careOf(second));
  }

  @Test
  void differentTextsWithTheSameSlug_areAllKept() {
    insertProduct("SR-1", "Dry clean only.");
    insertProduct("SR-2", "Dry clean only!");
    insertProduct("SR-3", "DRY CLEAN ONLY");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(careNames())
        .containsExactlyInAnyOrder("Dry clean only.", "Dry clean only!", "DRY CLEAN ONLY");
  }

  @Test
  void textWithoutLatinLetters_isKeptWithAGeneratedSlug() {
    UUID productId = insertProduct("SR-1", "డ్రై క్లీన్");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(careOf(productId)).matches("CARE\\|డ్రై క్లీన్\\|[0-9a-f]{8}\\|true");
  }

  @Test
  void missingOrBlankText_becomesNoTerm() {
    insertVariant(insertProduct("SR-1", null), "   ");
    insertProduct("SR-2", "");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(count("term where type <> 'COLOUR'")).isZero();
    assertThat(count("product where care_id is not null")).isZero();
    assertThat(count("product_variant where sale_label_id is not null")).isZero();
  }

  /** A term added later must not get a second slug for the same name. */
  @ParameterizedTest
  @ValueSource(strings = {"Café & crème – 50% off!", "Hand wash, cold", "--Iron  low--"})
  void slug_isTheOneTheApplicationWouldMake(String text) {
    insertProduct("SR-1", text);

    migrateTo(VERSION_UNDER_TEST);

    assertThat(
            jdbcTemplate.queryForObject(
                "select slug from term_migration_test.term where type = 'CARE'", String.class))
        .isEqualTo(Slugs.from(text));
  }

  private void migrateTo(String version) {
    Flyway.configure().dataSource(dataSource).schemas(SCHEMA).target(version).load().migrate();
  }

  private UUID insertProduct(String code, String careInstructions) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into term_migration_test.product
          (id, code, slug, name, care_instructions, created_at, updated_at)
        values (?, ?, ?, 'Saree', ?, now(), now())
        """,
        id,
        code,
        code,
        careInstructions);
    return id;
  }

  private UUID insertVariant(UUID productId, String saleLabel) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into term_migration_test.product_variant
          (id, product_id, colour_id, code, mrp_paise, sale_label, created_at, updated_at)
        values (?, ?, ?, 'SR-1-RED', 100000, ?, now(), now())
        """,
        id,
        productId,
        colourId,
        saleLabel);
    return id;
  }

  private String careOf(UUID productId) {
    return jdbcTemplate.queryForObject(
        """
        select concat_ws('|', term.type, term.name, term.slug, term.is_active::text)
        from term_migration_test.product product
        join term_migration_test.term term on term.id = product.care_id
        where product.id = ?
        """,
        String.class,
        productId);
  }

  private String saleLabelOf(UUID variantId) {
    return jdbcTemplate.queryForObject(
        """
        select concat_ws('|', term.type, term.name, term.slug, term.is_active::text)
        from term_migration_test.product_variant variant
        join term_migration_test.term term on term.id = variant.sale_label_id
        where variant.id = ?
        """,
        String.class,
        variantId);
  }

  private List<String> careNames() {
    return jdbcTemplate.queryForList(
        "select name from term_migration_test.term where type = 'CARE'", String.class);
  }

  private long count(String from) {
    Long rows =
        jdbcTemplate.queryForObject("select count(*) from " + SCHEMA + "." + from, Long.class);
    return rows == null ? 0 : rows;
  }
}
