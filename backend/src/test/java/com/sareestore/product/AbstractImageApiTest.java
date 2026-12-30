package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sareestore.support.SamplePhotos;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/** Uploads photos the way the admin app does: straight to storage, then a confirmation. */
abstract class AbstractImageApiTest extends AbstractCatalogueApiTest {

  static final String BUCKET = "saree-images";
  static final String JPEG = "image/jpeg";

  private static final HttpClient BROWSER = HttpClient.newHttpClient();

  final S3Client s3Client;

  AbstractImageApiTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, S3Client s3Client) {
    super(mockMvc, jdbcTemplate);
    this.s3Client = s3Client;
  }

  /** Where a browser sends one file, and the key that confirms it. */
  record Upload(URI url, String storageKey) {}

  @AfterEach
  void emptyBucket() {
    storedKeys().forEach(key -> s3Client.deleteObject(request -> request.bucket(BUCKET).key(key)));
  }

  static String imagesOf(UUID variantId) {
    return VARIANTS + "/" + variantId + "/images";
  }

  static Map<String, Object> uploadBody(String contentType, long bytes) {
    return Map.of("contentType", contentType, "bytes", bytes);
  }

  UUID addDraftVariant() throws Exception {
    return addVariant(addProduct("Temple Border"), colour("red"));
  }

  Upload requestUpload(UUID variantId, String contentType, long bytes) throws Exception {
    String body =
        post(imagesOf(variantId) + "/upload-url", uploadBody(contentType, bytes))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return new Upload(
        URI.create(JsonPath.read(body, "$.uploadUrl")), JsonPath.read(body, "$.storageKey"));
  }

  /** The status storage answers with. */
  static int send(URI url, String contentType, byte[] file) throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(url)
            .header("Content-Type", contentType)
            .PUT(HttpRequest.BodyPublishers.ofByteArray(file))
            .build();
    return BROWSER.send(request, BodyHandlers.discarding()).statusCode();
  }

  /** Uploads a file and returns the key that confirms it. */
  String upload(UUID variantId, byte[] file) throws Exception {
    Upload upload = requestUpload(variantId, JPEG, file.length);
    assertThat(send(upload.url(), JPEG, file)).isEqualTo(200);
    return upload.storageKey();
  }

  ResultActions confirm(UUID variantId, String storageKey, String altText) throws Exception {
    return post(imagesOf(variantId), Map.of("storageKey", storageKey, "altText", altText));
  }

  ResultActions uploadAndConfirm(UUID variantId, byte[] file) throws Exception {
    return confirm(variantId, upload(variantId, file), "Red silk saree");
  }

  UUID addImage(UUID variantId) throws Exception {
    return addImage(variantId, "Red silk saree");
  }

  UUID addImage(UUID variantId, String altText) throws Exception {
    return idIn(
        confirm(variantId, upload(variantId, SamplePhotos.jpeg(4, 3)), altText)
            .andExpect(status().isCreated()));
  }

  ResultActions change(UUID variantId, UUID imageId, Map<String, Object> body) throws Exception {
    return send(HttpMethod.PATCH, imagesOf(variantId) + "/" + imageId, body, "STAFF");
  }

  ResultActions delete(UUID variantId, UUID imageId) throws Exception {
    return send(HttpMethod.DELETE, imagesOf(variantId) + "/" + imageId, "", "STAFF");
  }

  ResultActions publish(UUID productId) throws Exception {
    return post(PRODUCTS + "/" + productId + "/publish", "");
  }

  List<String> storedKeys() {
    return s3Client.listObjectsV2(request -> request.bucket(BUCKET)).contents().stream()
        .map(S3Object::key)
        .toList();
  }

  String storageKeyOf(UUID imageId) {
    return jdbcTemplate.queryForObject(
        "select storage_key from product_image where id = ?", String.class, imageId);
  }

  long imageCount(UUID variantId) {
    Long count =
        jdbcTemplate.queryForObject(
            "select count(*) from product_image where variant_id = ?", Long.class, variantId);
    return count == null ? 0 : count;
  }
}
