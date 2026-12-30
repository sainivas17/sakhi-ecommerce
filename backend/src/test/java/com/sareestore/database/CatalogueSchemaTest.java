package com.sareestore.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.CatalogueRows;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** The rules Postgres enforces by itself, whatever the Java code does (STANDARDS §2.5). */
class CatalogueSchemaTest extends AbstractPersistenceTest {

  private final JdbcTemplate jdbcTemplate;
  private final CatalogueRows rows;

  @Autowired
  CatalogueSchemaTest(EntityManager entityManager, JdbcTemplate jdbcTemplate) {
    super(entityManager);
    this.jdbcTemplate = jdbcTemplate;
    this.rows = new CatalogueRows(jdbcTemplate);
  }

  @ParameterizedTest
  @CsvSource({"5, 6", "5, -1", "-1, 0"})
  void variant_whenReservedIsOutsideStock_isRejected(int onHand, int reserved) {
    UUID variantId = rows.insertVariant();

    assertRejectedBy(
        "product_variant_reserved_within_stock",
        () ->
            jdbcTemplate.update(
                "update product_variant set stock_on_hand = ?, stock_reserved = ? where id = ?",
                onHand,
                reserved,
                variantId));
  }

  @Test
  void variant_whenEveryPieceIsReserved_isAccepted() {
    UUID variantId = rows.insertVariant();

    assertThatCode(() ->
            jdbcTemplate.update(
                "update product_variant set stock_reserved = stock_on_hand where id = ?",
                variantId))
        .doesNotThrowAnyException();
  }

  @Test
  void variant_whenColourIsRepeatedOnOneProduct_isRejected() {
    UUID productId = rows.insertProduct("SR-1");
    UUID colourId = rows.insertColour();
    rows.insertVariant(productId, colourId);

    assertRejectedBy(
        "product_variant_product_colour_key", () -> rows.insertVariant(productId, colourId));
  }

  @Test
  void variantColour_whenRepeatedAsBodyAndBorder_isAccepted() {
    UUID colourId = rows.insertColour();
    UUID variantId = rows.insertVariant(rows.insertProduct("SR-1"), "teal_teal");
    rows.insertVariantColour(variantId, colourId, 1, "BODY");

    assertThatCode(() -> rows.insertVariantColour(variantId, colourId, 2, "BORDER"))
        .doesNotThrowAnyException();
  }

  /** An empty value is no part. */
  @ParameterizedTest
  @CsvSource({
    ", , product_variant_colour_once_except",
    ", BODY, product_variant_colour_once_except_border",
    "BODY, , product_variant_colour_once_except_border",
    ", BORDER, product_variant_colour_once_except_body",
    "BORDER, , product_variant_colour_once_except_body",
    "BODY, BODY, product_variant_colour_once_except_border",
    "BORDER, BORDER, product_variant_colour_once_except_body"
  })
  void variantColour_whenRepeatedInAnyOtherWay_isRejected(
      String first, String second, String index) {
    UUID colourId = rows.insertColour();
    UUID variantId = rows.insertVariant(rows.insertProduct("SR-1"), "teal_teal");
    rows.insertVariantColour(variantId, colourId, 1, first);

    assertRejectedBy(index, () -> rows.insertVariantColour(variantId, colourId, 2, second));
  }

  @Test
  void variantColour_whenThePartIsUnknown_isRejected() {
    UUID variantId = rows.insertVariant();
    UUID colourId = rows.insertColour();

    assertRejectedBy(
        "product_variant_colour_part_known",
        () -> rows.insertVariantColour(variantId, colourId, 2, "PALLU"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "red", "#B32", "#B3202G", "x#B3202A"})
  void variantColour_whenTheShadeIsNotAHexValue_isRejected(String shadeHex) {
    rows.insertVariant();

    assertRejectedBy(
        "product_variant_colour_shade_format",
        () -> jdbcTemplate.update("update product_variant_colour set shade_hex = ?", shadeHex));
  }

  @Test
  void image_whenTheLabelIsUnknown_isRejected() {
    rows.insertImage(rows.insertVariant(), true);

    assertRejectedBy(
        "product_image_label_known",
        () -> jdbcTemplate.update("update product_image set label = 'SLEEVE'"));
  }

  @ParameterizedTest
  @CsvSource({
    "true, 0, product_blouse_length_positive",
    "false, 0.8, product_blouse_length_needs_blouse_piece"
  })
  void product_whenTheBlouseLengthDoesNotFit_isRejected(
      boolean hasBlousePiece, BigDecimal length, String constraint) {
    rows.insertProduct("SR-1");

    assertRejectedBy(
        constraint,
        () ->
            jdbcTemplate.update(
                "update product set has_blouse_piece = ?, blouse_length_meters = ?",
                hasBlousePiece,
                length));
  }

  @Test
  void variantColour_whenThePositionIsTaken_isRejected() {
    UUID variantId = rows.insertVariant();
    UUID colourId = rows.insertColour();

    assertRejectedBy(
        "product_variant_colour_pkey", () -> rows.insertVariantColour(variantId, colourId, 1));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 6})
  void variantColour_whenThePositionIsNotOneToFive_isRejected(int position) {
    UUID variantId = rows.insertVariant();
    UUID colourId = rows.insertColour();

    assertRejectedBy(
        "product_variant_colour_position_range",
        () -> rows.insertVariantColour(variantId, colourId, position));
  }

  @Test
  void variant_whenMrpIsZero_isRejected() {
    UUID variantId = rows.insertVariant();

    assertRejectedBy(
        "product_variant_mrp_positive",
        () ->
            jdbcTemplate.update(
                "update product_variant set mrp_paise = 0 where id = ?", variantId));
  }

  @ParameterizedTest
  @CsvSource({"100000", "100001", "0"})
  void variant_whenSalePriceIsNotBetweenZeroAndMrp_isRejected(long salePricePaise) {
    UUID variantId = rows.insertVariant();

    assertRejectedBy(
        "product_variant_sale_price_below_mrp",
        () ->
            jdbcTemplate.update(
                "update product_variant set sale_price_paise = ? where id = ?",
                salePricePaise,
                variantId));
  }

  @Test
  void variant_whenCodeIsTaken_isRejected() {
    UUID first = rows.insertVariant();
    UUID second = rows.insertVariant();

    assertRejectedBy(
        "product_variant_code_key",
        () ->
            jdbcTemplate.update(
                """
                update product_variant
                set code = (select code from product_variant where id = ?)
                where id = ?
                """,
                first,
                second));
  }

  @Test
  void image_whenSecondPrimaryOnOneVariant_isRejected() {
    UUID variantId = rows.insertVariant();
    rows.insertImage(variantId, true);

    assertRejectedBy(
        "product_image_one_primary_per_variant", () -> rows.insertImage(variantId, true));
  }

  @Test
  void image_whenNotPrimary_canBeAddedNextToThePrimaryOne() {
    UUID variantId = rows.insertVariant();
    rows.insertImage(variantId, true);

    assertThatCode(
            () -> {
              rows.insertImage(variantId, false);
              rows.insertImage(variantId, false);
            })
        .doesNotThrowAnyException();
  }

  @Test
  void product_whenCodeIsTaken_isRejected() {
    rows.insertProduct("SR-1");

    assertRejectedBy("product_code_key", () -> rows.insertProduct("SR-1"));
  }

  @Test
  void product_whenSlugIsTaken_isRejected() {
    rows.insertProduct("SR-1");
    rows.insertProduct("SR-2");

    assertRejectedBy(
        "product_slug_key", () -> jdbcTemplate.update("update product set slug = 'same'"));
  }

  @Test
  void product_whenVisibilityIsUnknown_isRejected() {
    rows.insertProduct("SR-1");

    assertRejectedBy(
        "product_visibility_known",
        () -> jdbcTemplate.update("update product set visibility = 'HIDDEN'"));
  }

  @Test
  void product_whenCategoryDoesNotExist_isRejected() {
    rows.insertProduct("SR-1");

    assertRejectedBy(
        "product_category_id_fkey",
        () -> jdbcTemplate.update("update product set category_id = ?", UUID.randomUUID()));
  }

  @Test
  void term_whenSlugIsTakenWithinItsType_isRejected() {
    rows.insertTerm("CATEGORY", "silk", null);

    assertRejectedBy("term_type_slug_key", () -> rows.insertTerm("CATEGORY", "silk", null));
  }

  @Test
  void term_whenSlugIsUsedByAnotherType_isAccepted() {
    rows.insertTerm("CATEGORY", "silk", null);

    assertThatCode(() -> rows.insertTerm("FABRIC", "silk", null)).doesNotThrowAnyException();
  }

  @Test
  void term_whenTypeIsUnknown_isRejected() {
    assertRejectedBy("term_type_known", () -> rows.insertTerm("SIZE", "large", null));
  }

  @Test
  void term_whenHexValueIsNotOnAColour_isRejected() {
    assertRejectedBy(
        "term_colour_hex_only_for_colour", () -> rows.insertTerm("CATEGORY", "silk", "#FFFFFF"));
  }

  @Test
  void term_whenAColourHasNoHexValue_isRejected() {
    assertRejectedBy("term_colour_has_hex", () -> rows.insertTerm("COLOUR", "red", null));
  }

  @ParameterizedTest
  @ValueSource(strings = {"B3202A", "#B32", "#B3202A #FFD700", "#GGGGGG"})
  void term_whenAColourDoesNotHaveExactlyOneHexValue_isRejected(String colourHex) {
    assertRejectedBy("term_colour_has_hex", () -> rows.insertTerm("COLOUR", "red", colourHex));
  }

  @Test
  void adminUser_whenEmailIsTaken_isRejected() {
    rows.insertAdmin("owner@example.com", "OWNER");

    assertRejectedBy("admin_user_email_key", () -> rows.insertAdmin("owner@example.com", "STAFF"));
  }

  @Test
  void adminUser_whenEmailHasCapitals_isRejected() {
    assertRejectedBy(
        "admin_user_email_lowercase", () -> rows.insertAdmin("Owner@example.com", "OWNER"));
  }

  @Test
  void adminUser_whenRoleIsUnknown_isRejected() {
    assertRejectedBy(
        "admin_user_role_known", () -> rows.insertAdmin("owner@example.com", "SUPERUSER"));
  }

  @Test
  void refreshToken_whenHashIsTaken_isRejected() {
    UUID adminId = rows.insertAdmin("owner@example.com", "OWNER");
    rows.insertRefreshToken(adminId, "hash", UUID.randomUUID());

    assertRejectedBy(
        "refresh_token_token_hash_key",
        () -> rows.insertRefreshToken(adminId, "hash", UUID.randomUUID()));
  }

  @Test
  void refreshToken_whenFamilyAlreadyHasAUsableToken_isRejected() {
    UUID adminId = rows.insertAdmin("owner@example.com", "OWNER");
    UUID familyId = UUID.randomUUID();
    rows.insertRefreshToken(adminId, "first", familyId);

    assertRejectedBy(
        "refresh_token_one_live_per_family",
        () -> rows.insertRefreshToken(adminId, "second", familyId));
  }

  @Test
  void storeSettings_whenASecondRowIsAdded_isRejected() {
    assertRejectedBy(
        "store_settings_single_row",
        () ->
            jdbcTemplate.update(
                """
                insert into store_settings (id, store_name, created_at, updated_at)
                values (?, 'Second store', now(), now())
                """,
                UUID.randomUUID()));
  }

  @Test
  void storeSettings_whenTheSingletonMarkerIsFalse_isRejected() {
    assertRejectedBy(
        "store_settings_singleton_true",
        () -> jdbcTemplate.update("update store_settings set singleton = false"));
  }

  @Test
  void search_byPartOfAName_canUseTheTrigramIndex() {
    // Postgres prefers a full scan on a tiny table, so rule that out to see if the index fits.
    jdbcTemplate.execute("set local enable_seqscan = off");

    assertThat(
            jdbcTemplate.queryForList(
                "explain select id from product where name ilike '%temple%'", String.class))
        .anyMatch(line -> line.contains("product_search_idx"));
  }

  private static void assertRejectedBy(String constraint, ThrowingCallable statement) {
    assertThatThrownBy(statement)
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining(constraint);
  }
}
