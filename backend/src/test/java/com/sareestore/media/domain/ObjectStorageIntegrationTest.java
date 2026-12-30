package com.sareestore.media.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.MutableClock;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class ObjectStorageIntegrationTest extends AbstractIntegrationTest {

  private static final String TYPE = "image/png";
  private static final int MAX_BYTES = 10;

  private final ObjectStorage objectStorage;
  private final StoredFileCleanup storedFileCleanup;
  private final MutableClock clock;
  private final S3Client s3Client;

  @Autowired
  ObjectStorageIntegrationTest(
      ObjectStorage objectStorage,
      StoredFileCleanup storedFileCleanup,
      MutableClock clock,
      S3Client s3Client) {
    this.objectStorage = objectStorage;
    this.storedFileCleanup = storedFileCleanup;
    this.clock = clock;
    this.s3Client = s3Client;
  }

  @Test
  void uploadUrl_afterItExpires_isRefused() {
    byte[] file = {1, 2, 3};
    PreparedUpload upload =
        objectStorage.prepareUpload("pending/expiring", TYPE, file.length, Duration.ofSeconds(2));
    assertThat(send(upload.uploadUrl(), file)).isEqualTo(200);

    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(send(upload.uploadUrl(), file)).isEqualTo(403));
    objectStorage.delete("pending/expiring");
  }

  @Test
  void cleanup_deletesOnlyUnconfirmedFilesOlderThanADay() {
    String pending = "pending/" + UUID.randomUUID();
    String saved = "images/" + UUID.randomUUID();
    objectStorage.save(pending, new byte[1], TYPE);
    objectStorage.save(saved, new byte[1], TYPE);
    Instant stored =
        s3Client.headObject(request -> request.bucket("saree-images").key(pending)).lastModified();

    moveClockTo(stored.plus(Duration.ofHours(24)));
    storedFileCleanup.deleteAbandonedUploads();
    assertThat(objectStorage.read(pending, MAX_BYTES)).isPresent();

    moveClockTo(stored.plus(Duration.ofHours(24)).plusSeconds(1));
    storedFileCleanup.deleteAbandonedUploads();
    assertThat(objectStorage.read(pending, MAX_BYTES)).isEmpty();
    assertThat(objectStorage.read(saved, MAX_BYTES)).isPresent();
    objectStorage.delete(saved);
  }

  @Test
  void whenStorageCannotBeReached_failsAsUnavailable() {
    StorageProperties nowhere =
        new StorageProperties(
            URI.create("http://localhost:1"), "us-east-1", "bucket", "key", "secret");
    StorageConfiguration configuration = new StorageConfiguration();
    try (S3Client client = configuration.s3Client(nowhere);
        S3Presigner presigner = configuration.s3Presigner(nowhere, client)) {
      ObjectStorage unreachable = new ObjectStorage(client, presigner, nowhere);

      assertThatThrownBy(() -> unreachable.read("pending/file", MAX_BYTES))
          .isInstanceOf(StorageUnavailableException.class);
    }
  }

  private void moveClockTo(Instant time) {
    clock.advance(Duration.between(clock.instant(), time));
  }

  private static int send(URI url, byte[] file) {
    HttpRequest request =
        HttpRequest.newBuilder(url)
            .header("Content-Type", TYPE)
            .PUT(HttpRequest.BodyPublishers.ofByteArray(file))
            .build();
    return HttpClient.newHttpClient()
        .sendAsync(request, BodyHandlers.discarding())
        .join()
        .statusCode();
  }
}
