package com.sareestore.product;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.MutableClock;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Adds sarees through the admin API and reads them back without signing in. */
abstract class AbstractStorefrontTest extends AbstractCatalogueApiTest {

  static final String PUBLIC = "/api/v1/products";
  static final String NAMES = "$.items[*].name";

  final MutableClock clock;

  UUID silk;
  UUID cotton;
  UUID red;
  UUID blue;
  UUID gold;

  AbstractStorefrontTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, MutableClock clock) {
    super(mockMvc, jdbcTemplate);
    this.clock = clock;
  }

  @BeforeEach
  void addTerms() {
    silk = named("CATEGORY", "silk", "Silk");
    cotton = named("CATEGORY", "cotton", "Cotton");
    red = colour("red", "Red");
    blue = colour("blue", "Blue");
    gold = colour("gold", "Gold");
  }

  UUID named(String type, String slug, String name) {
    return rename(term(type, slug), name);
  }

  UUID colour(String slug, String name) {
    return rename(colour(slug), name);
  }

  private UUID rename(UUID termId, String name) {
    jdbcTemplate.update("update term set name = ? where id = ?", name, termId);
    return termId;
  }

  /** A draft in the category silk. */
  UUID draft(String name) throws Exception {
    return draft(name, Map.of());
  }

  UUID draft(String name, Map<String, Object> details) throws Exception {
    Map<String, Object> body = with(productBody(name), "categoryId", silk);
    body.putAll(details);
    return idIn(post(PRODUCTS, body).andExpect(status().isCreated()));
  }

  /** With a primary photo. */
  UUID variant(UUID productId, long mrpPaise, int quantity, UUID... colourIds) throws Exception {
    return variant(productId, Map.of("mrpPaise", mrpPaise, "initialQuantity", quantity), colourIds);
  }

  UUID variant(UUID productId, Map<String, Object> details, UUID... colourIds) throws Exception {
    Map<String, Object> body = variantBody(colourIds);
    body.putAll(details);
    UUID id =
        idIn(post(PRODUCTS + "/" + productId + "/variants", body).andExpect(status().isCreated()));
    rows.insertImage(id, true);
    return id;
  }

  /** Where shoppers find the only photo of a variant. */
  String photoUrl(UUID variantId) {
    return "https://images.example.com/"
        + jdbcTemplate.queryForObject(
            "select storage_key from product_image where variant_id = ?", String.class, variantId);
  }

  /** Later ones are newer. */
  void publish(UUID productId) throws Exception {
    clock.advance(Duration.ofMinutes(1));
    post(PRODUCTS + "/" + productId + "/publish", Map.of()).andExpect(status().isOk());
  }

  /** Published, with one red variant. */
  UUID saree(String name, long mrpPaise, int quantity) throws Exception {
    UUID productId = draft(name);
    variant(productId, mrpPaise, quantity, red);
    publish(productId);
    return productId;
  }

  void turnOffVariant(UUID variantId) throws Exception {
    put(
            VARIANTS + "/" + variantId,
            with(variantEdit(100_000, variantVersion(variantId)), "isActive", false))
        .andExpect(status().isOk());
  }

  ResultActions browse(String query) throws Exception {
    return open(PUBLIC + "?" + query).andExpect(status().isOk());
  }

  ResultActions open(String path) throws Exception {
    return mockMvc.perform(get(URI.create(path)));
  }

  String slugOf(UUID productId) {
    return jdbcTemplate.queryForObject(
        "select slug from product where id = ?", String.class, productId);
  }

  ResultActions openSaree(UUID productId) throws Exception {
    return open(PUBLIC + "/" + slugOf(productId));
  }
}
