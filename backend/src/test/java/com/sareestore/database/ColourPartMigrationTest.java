package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractIntegrationTest;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** V7 leaves existing sarees as they are, in a schema of its own. */
class ColourPartMigrationTest extends AbstractIntegrationTest {

  private static final String SCHEMA = "part_migration_test";

  private final JdbcTemplate jdbcTemplate;
  private final DataSource dataSource;

  @Autowired
  ColourPartMigrationTest(JdbcTemplate jdbcTemplate, DataSource dataSource) {
    this.jdbcTemplate = jdbcTemplate;
    this.dataSource = dataSource;
  }

  @AfterEach
  void dropSchema() {
    jdbcTemplate.execute("drop schema if exists " + SCHEMA + " cascade");
  }

  @Test
  void existingRows_keepTheirCodesAndColoursAndGetNoPartShadeLabelOrLength() {
    migrateTo("6");
    insertASareeWithTwoColoursAndAPhoto();
    List<String> before = variants();

    migrateTo("7");

    assertThat(before).containsExactly("red_gold|SR-1-RED-GOLD|red@1,gold@2");
    assertThat(variants()).isEqualTo(before);
    assertThat(count("product_variant_colour where part is not null or shade_hex is not null"))
        .isZero();
    assertThat(count("product_image where label is not null")).isZero();
    assertThat(count("product where blouse_length_meters is not null")).isZero();
    assertThat(count("store_settings where opening_hours is null and hold_hours = 48")).isOne();
  }

  private void migrateTo(String version) {
    Flyway.configure().dataSource(dataSource).schemas(SCHEMA).target(version).load().migrate();
  }

  private void insertASareeWithTwoColoursAndAPhoto() {
    UUID productId = UUID.randomUUID();
    UUID variantId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into part_migration_test.product
          (id, code, slug, name, has_blouse_piece, created_at, updated_at)
        values (?, 'SR-1', 'saree-sr-1', 'Saree', true, now(), now())
        """,
        productId);
    jdbcTemplate.update(
        """
        insert into part_migration_test.product_variant
          (id, product_id, colour_key, code, mrp_paise, created_at, updated_at)
        values (?, ?, 'red_gold', 'SR-1-RED-GOLD', 100000, now(), now())
        """,
        variantId,
        productId);
    addColour(variantId, "red", 1);
    addColour(variantId, "gold", 2);
    jdbcTemplate.update(
        """
        insert into part_migration_test.product_image
          (id, variant_id, storage_key, width, height, bytes, content_type, alt_text, is_primary,
           created_at, updated_at)
        values (?, ?, 'key', 1, 1, 1, 'image/jpeg', 'Saree', true, now(), now())
        """,
        UUID.randomUUID(),
        variantId);
  }

  private void addColour(UUID variantId, String slug, int position) {
    UUID termId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into part_migration_test.term
          (id, type, name, slug, colour_hex, created_at, updated_at)
        values (?, 'COLOUR', ?, ?, '#B3202A', now(), now())
        """,
        termId,
        slug,
        slug);
    jdbcTemplate.update(
        """
        insert into part_migration_test.product_variant_colour (variant_id, term_id, position)
        values (?, ?, ?)
        """,
        variantId,
        termId,
        position);
  }

  /** The key, the code, and each colour with its position. */
  private List<String> variants() {
    return jdbcTemplate.queryForList(
        """
        select concat_ws('|', variant.colour_key, variant.code,
          string_agg(term.slug || '@' || colour.position, ',' order by colour.position))
        from part_migration_test.product_variant variant
        join part_migration_test.product_variant_colour colour on colour.variant_id = variant.id
        join part_migration_test.term term on term.id = colour.term_id
        group by variant.id, variant.colour_key, variant.code
        """,
        String.class);
  }

  private Long count(String rows) {
    return jdbcTemplate.queryForObject("select count(*) from " + SCHEMA + "." + rows, Long.class);
  }
}
