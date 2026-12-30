package com.sareestore.product;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.CatalogueRows;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

/** Sends requests to the admin product API as staff, with committed rows. */
abstract class AbstractCatalogueApiTest extends AbstractIntegrationTest {

  static final String PRODUCTS = "/api/v1/admin/products";
  static final String VARIANTS = "/api/v1/admin/variants";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  final MockMvc mockMvc;
  final JdbcTemplate jdbcTemplate;
  final CatalogueRows rows;

  UUID staffId;

  AbstractCatalogueApiTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
    this.mockMvc = mockMvc;
    this.jdbcTemplate = jdbcTemplate;
    this.rows = new CatalogueRows(jdbcTemplate);
  }

  @BeforeEach
  void prepare() {
    jdbcTemplate.execute("alter sequence product_code_seq restart");
    staffId = rows.insertAdmin("staff@example.com", "STAFF");
  }

  @AfterEach
  void deleteRows() {
    Stream.of(
            "product_image",
            "product_term",
            "product_variant_colour",
            "product_variant",
            "product",
            "term",
            "audit_log",
            "admin_user")
        .forEach(table -> jdbcTemplate.update("delete from " + table));
  }

  /** Every field a new saree needs, and nothing else. */
  static Map<String, Object> productBody(String name) {
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    body.put("occasionIds", List.of());
    body.put("hasBlousePiece", false);
    body.put("isFeatured", false);
    return body;
  }

  static Map<String, Object> productBody(String code, String name, long version) {
    Map<String, Object> body = productBody(name);
    body.put("code", code);
    body.put("version", version);
    return body;
  }

  static Map<String, Object> variantBody(UUID... colourIds) {
    Map<String, Object> body = new HashMap<>();
    body.put("colours", plain(List.of(colourIds)));
    body.put("mrpPaise", 100_000);
    body.put("initialQuantity", 5);
    return body;
  }

  /** Colours without a part or shade. */
  static List<Map<String, Object>> plain(List<UUID> colourIds) {
    return colourIds.stream().map(id -> Map.<String, Object>of("termId", id)).toList();
  }

  static Map<String, Object> part(UUID colourId, String part) {
    return Map.of("termId", colourId, "part", part);
  }

  static Map<String, Object> shade(UUID colourId, String part, String shadeHex) {
    return Map.of("termId", colourId, "part", part, "shadeHex", shadeHex);
  }

  static Map<String, Object> variantEdit(long mrpPaise, long version) {
    Map<String, Object> body = new HashMap<>();
    body.put("mrpPaise", mrpPaise);
    body.put("isActive", true);
    body.put("version", version);
    return body;
  }

  static Map<String, Object> with(Map<String, Object> body, String field, Object value) {
    Map<String, Object> changed = new HashMap<>(body);
    changed.put(field, value);
    return changed;
  }

  UUID addProduct(String name) throws Exception {
    return idIn(post(PRODUCTS, productBody(name)).andExpect(status().isCreated()));
  }

  UUID addVariant(UUID productId, UUID... colourIds) throws Exception {
    return idIn(
        post(PRODUCTS + "/" + productId + "/variants", variantBody(colourIds))
            .andExpect(status().isCreated()));
  }

  UUID addVariant(UUID productId, int quantity, UUID... colourIds) throws Exception {
    return idIn(
        post(
                PRODUCTS + "/" + productId + "/variants",
                with(variantBody(colourIds), "initialQuantity", quantity))
            .andExpect(status().isCreated()));
  }

  static Map<String, Object> adjustment(int delta, int expectedStockOnHand) {
    Map<String, Object> body = new HashMap<>();
    body.put("delta", delta);
    body.put("reason", "COUNT_CORRECTION");
    body.put("expectedStockOnHand", expectedStockOnHand);
    return body;
  }

  ResultActions adjustStock(UUID variantId, Map<String, Object> body) throws Exception {
    return post(VARIANTS + "/" + variantId + "/adjust-stock", body);
  }

  /** Stands in for confirmed reservations, which arrive in slice 6.1. */
  void hold(UUID variantId, int pieces) {
    jdbcTemplate.update(
        "update product_variant set stock_reserved = ? where id = ?", pieces, variantId);
  }

  UUID colour(String slug) {
    return rows.insertTerm("COLOUR", slug, "#B3202A");
  }

  UUID term(String type, String slug) {
    return rows.insertTerm(type, slug, null);
  }

  void turnOff(UUID termId) {
    jdbcTemplate.update("update term set is_active = false where id = ?", termId);
  }

  ResultActions fetch(String path) throws Exception {
    return mockMvc.perform(get(path).with(asStaff()));
  }

  ResultActions fetchProduct(UUID productId) throws Exception {
    return fetch(PRODUCTS + "/" + productId);
  }

  ResultActions post(String path, Object body) throws Exception {
    return send(HttpMethod.POST, path, body);
  }

  ResultActions put(String path, Object body) throws Exception {
    return send(HttpMethod.PUT, path, body);
  }

  private ResultActions send(HttpMethod method, String path, Object body) throws Exception {
    return send(method, path, body, "STAFF");
  }

  ResultActions send(HttpMethod method, String path, Object body, String role) throws Exception {
    return mockMvc.perform(
        request(method, path)
            .with(as(role))
            .contentType(MediaType.APPLICATION_JSON)
            .content(JSON.writeValueAsString(body)));
  }

  RequestPostProcessor asStaff() {
    return as("STAFF");
  }

  private RequestPostProcessor as(String role) {
    return jwt()
        .jwt(token -> token.subject(staffId.toString()))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  static UUID idIn(ResultActions result) throws Exception {
    String body = result.andReturn().getResponse().getContentAsString();
    return UUID.fromString(JsonPath.read(body, "$.id"));
  }

  long variantVersion(UUID variantId) {
    return number("select version from product_variant where id = ?", variantId);
  }

  long productVersion(UUID productId) {
    return number("select version from product where id = ?", productId);
  }

  Instant soldOutAt(UUID productId) {
    Timestamp soldOutAt =
        jdbcTemplate.queryForObject(
            "select sold_out_at from product where id = ?", Timestamp.class, productId);
    return soldOutAt == null ? null : soldOutAt.toInstant();
  }

  long auditCount(String action) {
    return number("select count(*) from audit_log where action = ?", action);
  }

  /** One old and new value from the only entry for a record and action, as "old|new". */
  String audited(UUID entityId, String action, String field) {
    return jdbcTemplate.queryForObject(
        """
        select concat(before ->> ?, '|', after ->> ?)
        from audit_log where entity_id = ? and action = ? and admin_user_id = ?
        """,
        String.class,
        field,
        field,
        entityId,
        action,
        staffId);
  }

  private long number(String sql, Object argument) {
    Long value = jdbcTemplate.queryForObject(sql, Long.class, argument);
    return value == null ? 0 : value;
  }
}
