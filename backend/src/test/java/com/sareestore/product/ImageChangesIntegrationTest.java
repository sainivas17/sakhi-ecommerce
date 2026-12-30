package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.SamplePhotos;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.services.s3.S3Client;

/** Alt text, primary photo, order and deletion. */
class ImageChangesIntegrationTest extends AbstractImageApiTest {

  @Autowired
  ImageChangesIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, S3Client s3Client) {
    super(mockMvc, jdbcTemplate, s3Client);
  }

  @Test
  void secondPhoto_isNotPrimaryAndListedLast() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID first = addImage(variantId);
    UUID second = addImage(variantId);

    assertShown(productId, first, second);
    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].images[0].isPrimary").value(true))
        .andExpect(jsonPath("$.variants[0].images[1].isPrimary").value(false));
  }

  @Test
  void update_changesTheAltText() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId, "Old");

    change(variantId, imageId, Map.of("altText", " New "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.altText").value("New"))
        .andExpect(jsonPath("$.isPrimary").value(true));

    assertThat(audited(imageId, "IMAGE_UPDATED", "altText")).isEqualTo("Old|New");
  }

  @Test
  void update_changesOnlyTheLabel() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId);

    change(variantId, imageId, Map.of("label", "PALLU"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.label").value("PALLU"))
        .andExpect(jsonPath("$.altText").value("Red silk saree"));
    assertThat(audited(imageId, "IMAGE_UPDATED", "label")).isEqualTo("|PALLU");
  }

  @Test
  void update_withoutALabel_keepsIt() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId);
    change(variantId, imageId, Map.of("label", "PALLU")).andExpect(status().isOk());

    change(variantId, imageId, Map.of("altText", "New"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.label").value("PALLU"));
  }

  @Test
  void update_withALabelOfNull_removesIt() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId);
    change(variantId, imageId, Map.of("label", "PALLU")).andExpect(status().isOk());

    change(variantId, imageId, with(Map.of(), "label", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.label").isEmpty());
  }

  @Test
  void confirm_withALabel_storesItAndSeveralPhotosCanShareIt() throws Exception {
    UUID variantId = addDraftVariant();

    for (int number = 0; number < 2; number++) {
      Map<String, Object> body =
          Map.of(
              "storageKey", upload(variantId, SamplePhotos.jpeg(4, 3)),
              "altText", "Pallu",
              "label", "PALLU");
      post(imagesOf(variantId), body)
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.label").value("PALLU"));
    }
  }

  @Test
  void update_withAnUnknownLabel_isRejected() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId);

    change(variantId, imageId, Map.of("label", "SLEEVE"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void update_whenMadePrimary_replacesThePrimaryPhoto() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID first = addImage(variantId);
    UUID second = addImage(variantId);

    change(variantId, second, Map.of("isPrimary", true))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isPrimary").value(true));

    assertShown(productId, second, first);
    assertThat(audited(second, "IMAGE_UPDATED", "isPrimary")).isEqualTo("false|true");
  }

  @Test
  void update_whenNothingChanges_isNotAudited() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId, "Same");

    change(variantId, imageId, Map.of("altText", "Same", "isPrimary", true))
        .andExpect(status().isOk());

    assertThat(auditCount("IMAGE_UPDATED")).isZero();
  }

  @Test
  void update_whenPrimaryIsFalseOrAltTextTooLong_isRejected() throws Exception {
    UUID variantId = addDraftVariant();
    UUID imageId = addImage(variantId);

    change(variantId, imageId, Map.of("isPrimary", false))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("isPrimary"));
    change(variantId, imageId, Map.of("altText", "a".repeat(251)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("altText"));
  }

  @Test
  void photoOfAnotherColour_isNotFound() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID imageId = addImage(addVariant(productId, colour("red")));
    UUID blue = addVariant(productId, colour("blue"));

    change(blue, imageId, Map.of("altText", "New")).andExpect(status().isNotFound());
    delete(blue, imageId).andExpect(status().isNotFound());
  }

  @Test
  void reorder_changesTheOrderAfterThePrimaryPhoto() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID first = addImage(variantId);
    UUID second = addImage(variantId);
    UUID third = addImage(variantId);

    reorder(variantId, third, second, first).andExpect(status().isNoContent());

    assertShown(productId, first, third, second);
    assertThat(auditCount("IMAGES_REORDERED")).isEqualTo(1);
  }

  @Test
  void reorder_whenNotEveryPhotoOnce_isRejected() throws Exception {
    UUID variantId = addDraftVariant();
    UUID first = addImage(variantId);
    UUID second = addImage(variantId);

    for (UUID[] order :
        List.of(
            new UUID[] {first},
            new UUID[] {first, first},
            new UUID[] {first, second, UUID.randomUUID()})) {
      reorder(variantId, order)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errors[0].field").value("imageIds"));
    }
  }

  @Test
  void delete_removesThePhotoAndItsFileAndPromotesTheNext() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID first = addImage(variantId);
    UUID second = addImage(variantId);

    delete(variantId, first).andExpect(status().isNoContent());

    assertShown(productId, second);
    fetchProduct(productId).andExpect(jsonPath("$.variants[0].images[0].isPrimary").value(true));
    assertThat(storedKeys()).containsExactly(storageKeyOf(second));
    assertThat(auditCount("IMAGE_DELETED")).isEqualTo(1);
  }

  @Test
  void delete_whenLastPhotoOfAnActiveColourOnAPublishedSaree_isRejected() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID imageId = addImage(variantId);
    publishWithCategory(productId);

    delete(variantId, imageId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"));

    assertThat(storedKeys()).containsExactly(storageKeyOf(imageId));
  }

  @Test
  void delete_whenOnlyPhotosWithoutAltTextWouldBeLeft_isRejected() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID described = addImage(variantId);
    addImage(variantId, "");
    publishWithCategory(productId);

    delete(variantId, described)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"));
  }

  @Test
  void delete_whenTheColourIsTurnedOff_isAllowedOnAPublishedSaree() throws Exception {
    UUID productId = addProduct("Temple Border");
    addImage(addVariant(productId, colour("red")));
    publishWithCategory(productId);
    UUID turnedOff = addVariant(productId, colour("blue"));
    UUID imageId = addImage(turnedOff);

    delete(turnedOff, imageId).andExpect(status().isNoContent());
  }

  @Test
  void update_whenTheLastAltTextOfAPublishedSareeIsRemoved_isRejected() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID variantId = addVariant(productId, colour("red"));
    UUID imageId = addImage(variantId, "Red silk saree");
    publishWithCategory(productId);

    change(variantId, imageId, Map.of("altText", "  "))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"));

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].images[0].altText").value("Red silk saree"));
  }

  @Test
  void deleteColour_deletesItsFiles() throws Exception {
    UUID variantId = addDraftVariant();
    addImage(variantId);
    addImage(variantId);

    send(HttpMethod.DELETE, VARIANTS + "/" + variantId, "", "STAFF")
        .andExpect(status().isNoContent());

    assertThat(storedKeys()).isEmpty();
  }

  @Test
  void deleteColour_whenRejected_keepsItsFiles() throws Exception {
    UUID variantId = addDraftVariant();
    addImage(variantId);
    hold(variantId, 1);

    send(HttpMethod.DELETE, VARIANTS + "/" + variantId, "", "STAFF")
        .andExpect(status().isConflict());

    assertThat(storedKeys()).hasSize(1);
  }

  private void publishWithCategory(UUID productId) throws Exception {
    jdbcTemplate.update(
        "update product set category_id = ? where id = ?", term("CATEGORY", "silk"), productId);
    publish(productId).andExpect(status().isOk());
  }

  private ResultActions reorder(UUID variantId, UUID... imageIds) throws Exception {
    return put(imagesOf(variantId) + "/order", Map.of("imageIds", List.of(imageIds)));
  }

  private void assertShown(UUID productId, UUID... imageIds) throws Exception {
    Object[] ids = List.of(imageIds).stream().map(UUID::toString).toArray();
    fetchProduct(productId).andExpect(jsonPath("$.variants[0].images[*].id", contains(ids)));
  }
}
