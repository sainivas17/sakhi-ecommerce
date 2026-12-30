package com.sareestore.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Inserts catalogue rows with plain SQL, for tests of the database's own rules and for tests that
 * need another feature's rows without using its entities.
 */
public final class CatalogueRows {

  private final JdbcTemplate jdbcTemplate;

  public CatalogueRows(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  /** A colour of a new product, with 5 pieces on hand. */
  public UUID insertVariant() {
    return insertVariant(insertProduct(unique("SR")), insertColour());
  }

  public UUID insertVariant(UUID productId, UUID colourId) {
    UUID id =
        insertVariant(
            productId,
            jdbcTemplate.queryForObject(
                "select slug from term where id = ?", String.class, colourId));
    insertVariantColour(id, colourId, 1);
    return id;
  }

  /** A variant with 5 pieces on hand and no colour rows yet. */
  public UUID insertVariant(UUID productId, String colourKey) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into product_variant
          (id, product_id, colour_key, code, mrp_paise, stock_on_hand, created_at, updated_at)
        values (?, ?, ?, ?, 100000, 5, now(), now())
        """,
        id,
        productId,
        colourKey,
        unique("VARIANT"));
    return id;
  }

  public void insertVariantColour(UUID variantId, UUID colourId, int position) {
    insertVariantColour(variantId, colourId, position, null);
  }

  public void insertVariantColour(UUID variantId, UUID colourId, int position, String part) {
    jdbcTemplate.update(
        """
        insert into product_variant_colour (variant_id, term_id, position, part)
        values (?, ?, ?, ?)
        """,
        variantId,
        colourId,
        position,
        part);
  }

  public UUID insertProduct(String code) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into product (id, code, slug, name, created_at, updated_at)
        values (?, ?, ?, 'Saree', now(), now())
        """,
        id,
        code,
        unique("slug"));
    return id;
  }

  public UUID insertColour() {
    return insertTerm("COLOUR", unique("colour"), "#B3202A");
  }

  public UUID insertTerm(String type, String slug, String colourHex) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into term (id, type, name, slug, colour_hex, created_at, updated_at)
        values (?, ?, 'Term', ?, ?, now(), now())
        """,
        id,
        type,
        slug,
        colourHex);
    return id;
  }

  public void insertImage(UUID variantId, boolean isPrimary) {
    jdbcTemplate.update(
        """
        insert into product_image
          (id, variant_id, storage_key, width, height, bytes, content_type, alt_text, is_primary,
           created_at, updated_at)
        values (?, ?, ?, 1, 1, 1, 'image/jpeg', 'Saree', ?, now(), now())
        """,
        UUID.randomUUID(),
        variantId,
        unique("key"),
        isPrimary);
  }

  public UUID insertAdmin(String email, String role) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        """
        insert into admin_user (id, email, password_hash, name, role, created_at, updated_at)
        values (?, ?, 'hash', 'Admin', ?, now(), now())
        """,
        id,
        email,
        role);
    return id;
  }

  public void insertRefreshToken(UUID adminUserId, String tokenHash, UUID familyId) {
    jdbcTemplate.update(
        """
        insert into refresh_token
          (id, admin_user_id, token_hash, expires_at, family_id, family_started_at, created_at,
           updated_at)
        values (?, ?, ?, now(), ?, now(), now(), now())
        """,
        UUID.randomUUID(),
        adminUserId,
        tokenHash,
        familyId);
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID();
  }
}
