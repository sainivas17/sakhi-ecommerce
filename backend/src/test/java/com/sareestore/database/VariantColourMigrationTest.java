package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractIntegrationTest;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** V5 gives every existing variant its one colour as the main colour, in a schema of its own. */
class VariantColourMigrationTest extends AbstractIntegrationTest {

  private static final String SCHEMA = "colour_migration_test";
  private static final String VERSION_BEFORE = "4";
  private static final String VERSION_UNDER_TEST = "5";

  private final JdbcTemplate jdbcTemplate;
  private final DataSource dataSource;

  private UUID productId;

  @Autowired
  VariantColourMigrationTest(JdbcTemplate jdbcTemplate, DataSource dataSource) {
    this.jdbcTemplate = jdbcTemplate;
    this.dataSource = dataSource;
  }

  @BeforeEach
  void migrateToTheVersionBefore() {
    migrateTo(VERSION_BEFORE);
    productId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into colour_migration_test.product (id, code, slug, name, created_at, updated_at)
        values (?, 'SR-1', 'saree-sr-1', 'Saree', now(), now())
        """,
        productId);
  }

  @AfterEach
  void dropSchema() {
    jdbcTemplate.execute("drop schema if exists " + SCHEMA + " cascade");
  }

  @Test
  void existingVariants_keepTheirColourAsTheMainOneAndGetItsSlugAsKey() {
    UUID red = insertVariant("red", "SR-1-RED");
    UUID redAndGold = insertVariant("red-and-gold", "SR-1-RED-AND-GOLD");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(coloursOf(red)).isEqualTo("red|SR-1-RED|red@1");
    assertThat(coloursOf(redAndGold)).isEqualTo("red-and-gold|SR-1-RED-AND-GOLD|red-and-gold@1");
  }

  @Test
  void existingVariants_keepTheirPriceAndStock() {
    UUID red = insertVariant("red", "SR-1-RED");

    migrateTo(VERSION_UNDER_TEST);

    assertThat(
            jdbcTemplate.queryForObject(
                """
                select concat_ws('|', mrp_paise, stock_on_hand, stock_reserved)
                from colour_migration_test.product_variant where id = ?
                """,
                String.class,
                red))
        .isEqualTo("100000|5|2");
  }

  private void migrateTo(String version) {
    Flyway.configure().dataSource(dataSource).schemas(SCHEMA).target(version).load().migrate();
  }

  private UUID insertVariant(String colourSlug, String code) {
    UUID colourId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into colour_migration_test.term
          (id, type, name, slug, colour_hex, created_at, updated_at)
        values (?, 'COLOUR', ?, ?, '#B3202A', now(), now())
        """,
        colourId,
        colourSlug,
        colourSlug);
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into colour_migration_test.product_variant
          (id, product_id, colour_id, code, mrp_paise, stock_on_hand, stock_reserved, created_at,
           updated_at)
        values (?, ?, ?, ?, 100000, 5, 2, now(), now())
        """,
        id,
        productId,
        colourId,
        code);
    return id;
  }

  /** The key, the code, and each colour with its position. */
  private String coloursOf(UUID variantId) {
    return jdbcTemplate.queryForObject(
        """
        select concat_ws('|', variant.colour_key, variant.code,
                         string_agg(term.slug || '@' || colour.position, ','))
        from colour_migration_test.product_variant variant
        join colour_migration_test.product_variant_colour colour on colour.variant_id = variant.id
        join colour_migration_test.term term on term.id = colour.term_id
        where variant.id = ?
        group by variant.id, variant.colour_key, variant.code
        """,
        String.class,
        variantId);
  }
}
