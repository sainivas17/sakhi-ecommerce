package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.MutableClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Publishing, and what stays fixed or required afterwards (SPEC §5.1). */
class PublishingIntegrationTest extends AbstractCatalogueApiTest {

  private final MutableClock clock;

  private UUID category;
  private UUID productId;
  private UUID variantId;

  @Autowired
  PublishingIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, MutableClock clock) {
    super(mockMvc, jdbcTemplate);
    this.clock = clock;
  }

  @BeforeEach
  void addAPublishableProduct() throws Exception {
    category = term("CATEGORY", "silk");
    productId = idIn(post(PRODUCTS, with(productBody("Temple"), "categoryId", category)));
    variantId = addVariant(productId, 5, colour("red"));
    rows.insertImage(variantId, true);
  }

  @Test
  void publish_ofACompleteProduct_showsItAndRecordsIt() throws Exception {
    change("publish")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.visibility").value("PUBLISHED"))
        .andExpect(jsonPath("$.publishedAt").value(clock.instant().toString()));

    assertThat(audited(productId, "PRODUCT_PUBLISHED", "visibility")).isEqualTo("DRAFT|PUBLISHED");
  }

  @Test
  void publish_withNoPieces_isAccepted() throws Exception {
    adjustStock(variantId, adjustment(-5, 5));

    change("publish").andExpect(status().isOk());
  }

  @Test
  void publish_ofAnEmptyProduct_listsEverythingMissing() throws Exception {
    UUID empty = addProduct("Empty");

    post(PRODUCTS + "/" + empty + "/publish", Map.of())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"))
        .andExpect(jsonPath("$.errors[*].field", contains("categoryId", "variants")));
    fetchProduct(empty).andExpect(jsonPath("$.visibility").value("DRAFT"));
  }

  @Test
  void publish_withoutAnActiveVariant_isRejected() throws Exception {
    turnOffVariant(0).andExpect(status().isOk());

    expectMissing(change("publish"), "variants");
  }

  @Test
  void publish_whenAnActiveVariantHasNoPhoto_namesItsCode() throws Exception {
    addVariant(productId, colour("blue"));

    expectMissing(change("publish"), "variants")
        .andExpect(jsonPath("$.errors[0].message").value(containsString("SR-0001-BLUE")));
  }

  @Test
  void publish_whenThePhotoHasNoAltText_isRejected() throws Exception {
    jdbcTemplate.update("update product_image set alt_text = ' '");

    expectMissing(change("publish"), "variants");
  }

  @Test
  void publish_whenThePhotoHasNoLabel_isAccepted() throws Exception {
    change("publish")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.variants[0].images[0].label").isEmpty());
  }

  @Test
  void publish_whenOnlyATurnedOffVariantHasNoPhoto_isAccepted() throws Exception {
    UUID blue = addVariant(productId, colour("blue"));
    put(VARIANTS + "/" + blue, with(variantEdit(100_000, 0), "isActive", false));

    change("publish").andExpect(status().isOk());
  }

  @Test
  void publish_again_changesNothing() throws Exception {
    change("publish");
    long version = productVersion(productId);

    change("publish").andExpect(status().isOk());

    assertThat(productVersion(productId)).isEqualTo(version);
    assertThat(auditCount("PRODUCT_PUBLISHED")).isEqualTo(1);
  }

  @Test
  void unpublish_makesItADraftAndKeepsTheFirstPublishDate() throws Exception {
    String firstPublished = clock.instant().toString();
    change("publish");
    clock.advance(Duration.ofDays(1));

    change("unpublish")
        .andExpect(jsonPath("$.visibility").value("DRAFT"))
        .andExpect(jsonPath("$.publishedAt").value(firstPublished));
    change("publish").andExpect(jsonPath("$.publishedAt").value(firstPublished));
    assertThat(audited(productId, "PRODUCT_UNPUBLISHED", "visibility"))
        .isEqualTo("PUBLISHED|DRAFT");
  }

  @Test
  void unpublish_doesNotUnlockTheCodeOrTheColours() throws Exception {
    change("publish");
    change("unpublish");

    updateProduct("NEW-1", category).andExpect(status().isConflict());
    put(
            VARIANTS + "/" + variantId,
            with(variantEdit(100_000, 0), "colours", plain(List.of(colour("blue")))))
        .andExpect(status().isConflict());
  }

  @ParameterizedTest
  @ValueSource(strings = {"publish", "unpublish"})
  void archivedProduct_canBeBroughtBack(String action) throws Exception {
    change("archive").andExpect(jsonPath("$.visibility").value("ARCHIVED"));

    change(action)
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.visibility").value("publish".equals(action) ? "PUBLISHED" : "DRAFT"));
    assertThat(audited(productId, "PRODUCT_ARCHIVED", "visibility")).isEqualTo("DRAFT|ARCHIVED");
  }

  @Test
  void archivedProduct_thatIsIncomplete_cannotBePublished() throws Exception {
    change("archive");
    jdbcTemplate.update("delete from product_image");

    expectMissing(change("publish"), "variants");
  }

  @ParameterizedTest
  @ValueSource(strings = {"publish", "unpublish", "archive"})
  void change_ofAnUnknownProduct_isNotFound(String action) throws Exception {
    post(PRODUCTS + "/" + UUID.randomUUID() + "/" + action, Map.of())
        .andExpect(status().isNotFound());
  }

  @Test
  void firstPublish_ofASoldOutProduct_startsItsSoldOutTime() throws Exception {
    adjustStock(variantId, adjustment(-5, 5));
    clock.advance(Duration.ofDays(30));

    change("publish").andExpect(jsonPath("$.soldOutAt").value(clock.instant().toString()));
  }

  @Test
  void laterPublish_ofASoldOutProduct_keepsItsSoldOutTime() throws Exception {
    change("publish");
    String soldOut = clock.instant().toString();
    adjustStock(variantId, adjustment(-5, 5));
    change("unpublish");
    clock.advance(Duration.ofDays(30));

    change("publish").andExpect(jsonPath("$.soldOutAt").value(soldOut));
  }

  @Test
  void addVariant_toAPublishedProduct_isTurnedOffUntilItHasAPhoto() throws Exception {
    change("publish");
    UUID blue = addVariant(productId, colour("blue"));
    fetchProduct(productId).andExpect(jsonPath("$.variants[*].isActive", contains(true, false)));

    expectMissing(put(VARIANTS + "/" + blue, variantEdit(100_000, 0)), "variants");

    rows.insertImage(blue, true);
    put(VARIANTS + "/" + blue, variantEdit(100_000, 0))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isActive").value(true));
  }

  @Test
  void updateOfAPublishedProduct_withoutACategory_isRejected() throws Exception {
    change("publish");

    expectMissing(updateProduct("SR-0001", null), "categoryId");

    fetchProduct(productId).andExpect(jsonPath("$.categoryId").value(category.toString()));
  }

  @Test
  void updateOfAPublishedProduct_thatStaysComplete_isAccepted() throws Exception {
    change("publish");

    updateProduct("SR-0001", category).andExpect(status().isOk());
  }

  @Test
  void turnOff_ofTheLastActiveVariantOfAPublishedProduct_isRejected() throws Exception {
    change("publish");

    expectMissing(turnOffVariant(0), "variants");

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].isActive").value(true));
  }

  @Test
  void delete_ofTheLastActiveVariantOfAPublishedProduct_isRejected() throws Exception {
    change("publish");

    expectMissing(mockMvc.perform(delete(VARIANTS + "/" + variantId).with(asStaff())), "variants");

    fetchProduct(productId).andExpect(jsonPath("$.variants.length()").value(1));
  }

  private ResultActions change(String action) throws Exception {
    return post(PRODUCTS + "/" + productId + "/" + action, Map.of());
  }

  private ResultActions updateProduct(String code, UUID categoryId) throws Exception {
    return put(
        PRODUCTS + "/" + productId,
        with(productBody(code, "Temple", productVersion(productId)), "categoryId", categoryId));
  }

  private ResultActions turnOffVariant(long version) throws Exception {
    return put(VARIANTS + "/" + variantId, with(variantEdit(100_000, version), "isActive", false));
  }

  private static ResultActions expectMissing(ResultActions result, String field) throws Exception {
    return result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }
}
