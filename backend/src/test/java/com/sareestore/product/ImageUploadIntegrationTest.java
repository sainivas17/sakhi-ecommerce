package com.sareestore.product;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.SamplePhotos;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

/** Upload URLs and confirming uploads, against real object storage. */
class ImageUploadIntegrationTest extends AbstractImageApiTest {

  private static final int MAX_BYTES = 8 * 1024 * 1024;

  @Autowired
  ImageUploadIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, S3Client s3Client) {
    super(mockMvc, jdbcTemplate, s3Client);
  }

  @ParameterizedTest
  @ValueSource(strings = {"OWNER", "STAFF"})
  void upload_worksForBothRoles(String role) throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = upload(variantId, SamplePhotos.jpeg(4, 3));

    send(HttpMethod.POST, imagesOf(variantId) + "/upload-url", uploadBody(JPEG, 100), role)
        .andExpect(status().isOk());
    send(
            HttpMethod.POST,
            imagesOf(variantId),
            Map.of("storageKey", storageKey, "altText", ""),
            role)
        .andExpect(status().isCreated());
  }

  @Test
  void uploadUrl_isForAPendingFileAndLastsTenMinutes() throws Exception {
    UUID variantId = addDraftVariant();

    post(imagesOf(variantId) + "/upload-url", uploadBody(JPEG, 100))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.storageKey").value(startsWith("pending/" + variantId + "/")))
        .andExpect(jsonPath("$.uploadUrl").value(containsString("X-Amz-Expires=600")))
        .andExpect(jsonPath("$.expiresAt").isNotEmpty());
  }

  @ParameterizedTest
  @CsvSource({
    "image/svg+xml, 100, contentType",
    "image/heic, 100, contentType",
    "image/jpeg, 0, bytes",
    "image/jpeg, 8388609, bytes"
  })
  void uploadUrl_whenTypeOrSizeIsNotAllowed_isRejected(String type, long bytes, String field)
      throws Exception {
    post(imagesOf(addDraftVariant()) + "/upload-url", uploadBody(type, bytes))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value(field));
  }

  @Test
  void uploadUrl_whenTheColourDoesNotExist_returnsNotFound() throws Exception {
    post(imagesOf(UUID.randomUUID()) + "/upload-url", uploadBody(JPEG, 100))
        .andExpect(status().isNotFound());
  }

  @Test
  void uploadUrl_forAnotherLocation_isRefusedByStorage() throws Exception {
    Upload upload = requestUpload(addDraftVariant(), JPEG, 3);
    URI elsewhere = URI.create(upload.url().toString().replace("/pending/", "/images/"));

    assertThat(send(elsewhere, JPEG, new byte[3])).isEqualTo(403);
    assertThat(storedKeys()).isEmpty();
  }

  @Test
  void uploadUrl_forAnotherTypeOrSize_isRefusedByStorage() throws Exception {
    Upload upload = requestUpload(addDraftVariant(), JPEG, 3);

    assertThat(send(upload.url(), "text/html", new byte[3])).isEqualTo(403);
    assertThat(send(upload.url(), JPEG, new byte[4])).isEqualTo(403);
    assertThat(storedKeys()).isEmpty();
  }

  @Test
  void confirm_movesTheFileAndSavesThePhoto() throws Exception {
    UUID variantId = addDraftVariant();
    byte[] file = SamplePhotos.jpeg(40, 30);
    String pendingKey = upload(variantId, file);

    ResultActions result = confirm(variantId, pendingKey, " Red silk saree ");

    UUID imageId = idIn(result);
    String finalKey = storageKeyOf(imageId);
    result
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", imagesOf(variantId) + "/" + imageId))
        .andExpect(jsonPath("$.url").value("https://images.example.com/" + finalKey))
        .andExpect(jsonPath("$.width").value(40))
        .andExpect(jsonPath("$.height").value(30))
        .andExpect(jsonPath("$.altText").value("Red silk saree"))
        .andExpect(jsonPath("$.isPrimary").value(true));
    assertThat(finalKey).startsWith("images/");
    assertThat(storedKeys()).containsExactly(finalKey);
    assertThat(
            s3Client
                .getObjectAsBytes(request -> request.bucket(BUCKET).key(finalKey))
                .asByteArray())
        .isEqualTo(file);
    assertThat(auditCount("IMAGE_ADDED")).isEqualTo(1);
  }

  @Test
  void confirm_storesTheRealTypeAndLetsCachesKeepTheFile() throws Exception {
    UUID variantId = addDraftVariant();

    // A WebP file that the browser called a JPEG.
    UUID imageId = idIn(uploadAndConfirm(variantId, SamplePhotos.webp("lossy.webp")));

    HeadObjectResponse stored =
        s3Client.headObject(request -> request.bucket(BUCKET).key(storageKeyOf(imageId)));
    assertThat(stored.contentType()).isEqualTo("image/webp");
    assertThat(stored.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
  }

  @Test
  void confirm_whenThePhotoIsStoredSideways_savesTheSizeAsDisplayed() throws Exception {
    uploadAndConfirm(addDraftVariant(), SamplePhotos.jpegTurned(40, 30, 6))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.width").value(30))
        .andExpect(jsonPath("$.height").value(40));
  }

  @Test
  void confirm_whenRepeated_returnsTheSavedPhoto() throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = upload(variantId, SamplePhotos.jpeg(4, 3));
    UUID first = idIn(confirm(variantId, storageKey, "First").andExpect(status().isCreated()));

    confirm(variantId, storageKey, "Second")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(first.toString()))
        .andExpect(jsonPath("$.altText").value("First"));

    assertThat(imageCount(variantId)).isEqualTo(1);
    assertThat(storedKeys()).containsExactly(storageKeyOf(first));
  }

  @Test
  void confirm_whenRepeatedOnAFullColour_returnsTheSavedPhoto() throws Exception {
    UUID variantId = addDraftVariant();
    fill(variantId, 7);
    String storageKey = upload(variantId, SamplePhotos.jpeg(4, 3));
    confirm(variantId, storageKey, "Last").andExpect(status().isCreated());

    confirm(variantId, storageKey, "Last").andExpect(status().isOk());
  }

  @Test
  void confirm_whenSentSeveralTimesAtOnce_savesOnePhoto() throws Exception {
    UUID variantId = addDraftVariant();
    fill(variantId, 7);
    String storageKey = upload(variantId, SamplePhotos.jpeg(4, 3));

    List<Integer> statuses =
        atOnce(List.of(storageKey, storageKey, storageKey, storageKey), variantId);

    assertThat(statuses).containsExactlyInAnyOrder(201, 200, 200, 200);
    assertThat(imageCount(variantId)).isEqualTo(8);
    assertThat(storedKeys()).hasSize(1);
  }

  @Test
  void confirm_whenDifferentPhotosRaceForTheLastPlace_savesOne() throws Exception {
    UUID variantId = addDraftVariant();
    fill(variantId, 7);
    List<String> storageKeys = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      storageKeys.add(upload(variantId, SamplePhotos.jpeg(4, 3)));
    }

    List<Integer> statuses = atOnce(storageKeys, variantId);

    assertThat(statuses).containsExactlyInAnyOrder(201, 409, 409);
    assertThat(imageCount(variantId)).isEqualTo(8);
    assertThat(storedKeys().stream().filter(key -> key.startsWith("images/"))).hasSize(1);
  }

  @Test
  void ninthPhoto_isRejectedAtBothSteps() throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = upload(variantId, SamplePhotos.jpeg(4, 3));
    fill(variantId, 8);

    post(imagesOf(variantId) + "/upload-url", uploadBody(JPEG, 100))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));
    confirm(variantId, storageKey, "")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));
  }

  @Test
  void confirm_whenTheFileIsNotAnAcceptedPhoto_isRejectedAndNothingIsPublished() throws Exception {
    UUID variantId = addDraftVariant();

    assertFileRejected(variantId, "<svg/>".getBytes(UTF_8), "JPEG, PNG or WebP");
    assertFileRejected(variantId, SamplePhotos.jpegWithGps(), "place where it was taken");
    assertFileRejected(variantId, SamplePhotos.pngClaiming(9000, 9000), "40 megapixels");
    assertFileRejected(variantId, SamplePhotos.firstHalfOf(SamplePhotos.jpeg(200, 200)), "damaged");

    assertThat(imageCount(variantId)).isZero();
    assertThat(storedKeys()).allMatch(key -> key.startsWith("pending/"));
  }

  @Test
  void confirm_whenTheStoredFileIsTooLarge_isRejected() throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = requestUpload(variantId, JPEG, 100).storageKey();
    s3Client.putObject(
        request -> request.bucket(BUCKET).key(storageKey),
        RequestBody.fromBytes(new byte[MAX_BYTES + 1]));

    confirm(variantId, storageKey, "")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].message").value("must be 8 MB or smaller"));
  }

  @Test
  void confirm_whenNothingWasUploaded_isRejected() throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = requestUpload(variantId, JPEG, 100).storageKey();

    confirm(variantId, storageKey, "")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("storageKey"));
  }

  @Test
  void confirm_withTheKeyOfAnotherColour_isRejected() throws Exception {
    UUID productId = addProduct("Temple Border");
    UUID red = addVariant(productId, colour("red"));
    UUID blue = addVariant(productId, colour("blue"));
    String storageKey = upload(red, SamplePhotos.jpeg(4, 3));

    confirm(blue, storageKey, "")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("storageKey"));
  }

  @Test
  void confirm_whenTheColourIsGone_returnsNotFound() throws Exception {
    UUID missing = UUID.randomUUID();

    confirm(missing, "pending/" + missing + "/" + UUID.randomUUID(), "")
        .andExpect(status().isNotFound());
  }

  @Test
  void confirm_whenStorageFails_returnsUnavailable() throws Exception {
    UUID variantId = addDraftVariant();
    String storageKey = requestUpload(variantId, JPEG, 100).storageKey();
    // Without its bucket, storage answers every request with an error.
    s3Client.deleteBucket(request -> request.bucket(BUCKET));
    try {
      confirm(variantId, storageKey, "")
          .andExpect(status().isServiceUnavailable())
          .andExpect(jsonPath("$.code").value("STORAGE_UNAVAILABLE"));
    } finally {
      s3Client.createBucket(request -> request.bucket(BUCKET));
    }
  }

  private void assertFileRejected(UUID variantId, byte[] file, String reason) throws Exception {
    uploadAndConfirm(variantId, file)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("storageKey"))
        .andExpect(jsonPath("$.errors[0].message").value(containsString(reason)));
  }

  /** Photos that exist only in the database. */
  private void fill(UUID variantId, int images) {
    for (int i = 0; i < images; i++) {
      rows.insertImage(variantId, false);
    }
  }

  private List<Integer> atOnce(List<String> storageKeys, UUID variantId) throws Exception {
    List<Callable<Integer>> requests =
        storageKeys.stream()
            .<Callable<Integer>>map(
                key -> () -> confirm(variantId, key, "").andReturn().getResponse().getStatus())
            .toList();
    try (ExecutorService threads = Executors.newFixedThreadPool(requests.size())) {
      List<Integer> statuses = new ArrayList<>();
      for (Future<Integer> response : threads.invokeAll(requests)) {
        statuses.add(response.get());
      }
      return statuses;
    }
  }
}
