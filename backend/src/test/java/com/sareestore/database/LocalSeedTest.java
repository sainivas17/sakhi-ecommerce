package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.support.AbstractIntegrationTest;
import java.io.IOException;
import java.util.Objects;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.FileCopyUtils;

/** The sample catalogue for local development, applied to a schema of its own. */
class LocalSeedTest extends AbstractIntegrationTest {

  private static final String LOCATIONS_PROPERTY = "spring.flyway.locations";
  private static final String SCHEMA = "local_seed_test";

  private final JdbcTemplate jdbcTemplate;
  private final DataSource dataSource;

  @Autowired
  LocalSeedTest(JdbcTemplate jdbcTemplate, DataSource dataSource) {
    this.jdbcTemplate = jdbcTemplate;
    this.dataSource = dataSource;
  }

  @AfterEach
  void dropSchema() {
    jdbcTemplate.execute("drop schema if exists " + SCHEMA + " cascade");
  }

  @Test
  void seed_withTheLocalProfileLocations_addsASampleCatalogue() throws IOException {
    migrateWithLocalLocations();

    assertThat(count("product")).isEqualTo(5);
    assertThat(count("product_variant")).isEqualTo(10);
  }

  @Test
  void seed_linksEveryVariantToItsColoursInOrder() throws IOException {
    migrateWithLocalLocations();

    assertThat(
            jdbcTemplate.queryForList(
                """
                select variant.code
                from local_seed_test.product_variant variant
                where variant.colour_key is distinct from (
                  select string_agg(term.slug, '_' order by colour.position)
                  from local_seed_test.product_variant_colour colour
                  join local_seed_test.term term on term.id = colour.term_id
                  where colour.variant_id = variant.id)
                """,
                String.class))
        .isEmpty();
    assertThat(count("product_variant_colour")).isEqualTo(13);
  }

  @Test
  void seed_whenRunAgain_addsNothing() throws IOException {
    migrateWithLocalLocations();
    long variants = count("product_variant");
    long images = count("product_image");
    long terms = count("term");
    long colours = count("product_variant_colour");

    // Flyway repeats a repeatable migration when its file changes.
    jdbcTemplate.update(
        "update " + SCHEMA + ".flyway_schema_history set checksum = 0 where version is null");
    migrateWithLocalLocations();

    assertThat(count("product_variant")).isEqualTo(variants);
    assertThat(count("product_image")).isEqualTo(images);
    assertThat(count("term")).isEqualTo(terms);
    assertThat(count("product_variant_colour")).isEqualTo(colours);
  }

  @Test
  void seed_everyColourOfAPublishedProduct_hasAPrimaryImage() throws IOException {
    migrateWithLocalLocations();

    Long coloursWithoutImage =
        jdbcTemplate.queryForObject(
            """
            select count(*)
            from local_seed_test.product_variant variant
            join local_seed_test.product product on product.id = variant.product_id
            where product.visibility = 'PUBLISHED'
              and not exists (
                select 1 from local_seed_test.product_image image
                where image.variant_id = variant.id and image.is_primary)
            """,
            Long.class);

    assertThat(coloursWithoutImage).isZero();
  }

  @Test
  void seed_linksEveryProductToItsCareTermAndTheSaleToItsLabel() throws IOException {
    migrateWithLocalLocations();

    assertThat(count("product where care_id is not null")).isEqualTo(5);
    assertThat(count("product_variant where sale_label_id is not null")).isEqualTo(1);
  }

  @Test
  void seed_hasPartsShadesLabelsAndOpeningHours() throws IOException {
    migrateWithLocalLocations();

    assertThat(count("product_variant_colour where part is not null")).isEqualTo(4);
    assertThat(count("product_variant_colour where shade_hex is not null")).isEqualTo(2);
    assertThat(count("product_image where label is not null")).isEqualTo(2);
    assertThat(count("product where blouse_length_meters is not null")).isEqualTo(3);
    assertThat(count("store_settings where opening_hours is not null")).isEqualTo(1);
  }

  @ParameterizedTest
  @ValueSource(strings = {"application.yaml", "application-test.yaml", "application-prod.yaml"})
  void seed_isNotListedOutsideTheLocalProfile(String file) throws IOException {
    String contents =
        FileCopyUtils.copyToString(new EncodedResource(new ClassPathResource(file)).getReader());

    assertThat(contents).doesNotContain("db/seed");
  }

  @Test
  void seed_isNotLoadedByTheTestProfile() {
    assertThat(jdbcTemplate.queryForObject("select count(*) from product", Long.class)).isZero();
  }

  private void migrateWithLocalLocations() throws IOException {
    Object locations =
        new YamlPropertySourceLoader()
            .load("local", new ClassPathResource("application-local.yaml")).stream()
                .map(source -> source.getProperty(LOCATIONS_PROPERTY))
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow();
    Flyway.configure()
        .dataSource(dataSource)
        .schemas(SCHEMA)
        .locations(locations.toString().split(",", -1))
        .load()
        .migrate();
  }

  private long count(String table) {
    Long rows =
        jdbcTemplate.queryForObject("select count(*) from " + SCHEMA + "." + table, Long.class);
    return Objects.requireNonNull(rows);
  }
}
