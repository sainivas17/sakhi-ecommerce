package com.sareestore.media.domain;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/**
 * The bucket that holds photos. Except for {@link #prepareUpload}, every method is a network call,
 * so never call one inside a database transaction (STANDARDS §2.4).
 */
@Component
class ObjectStorage {

  /** A file never changes under its key, so browsers and the CDN may keep it. */
  static final String CACHE_FOREVER = "public, max-age=31536000, immutable";

  private static final Logger LOG = LoggerFactory.getLogger(ObjectStorage.class);

  private final S3Client s3Client;
  private final S3Presigner s3Presigner;
  private final String bucket;

  ObjectStorage(S3Client s3Client, S3Presigner s3Presigner, StorageProperties properties) {
    this.s3Client = s3Client;
    this.s3Presigner = s3Presigner;
    this.bucket = properties.bucket();
  }

  /** Signs a URL that accepts one file of exactly this type and size, under this key only. */
  PreparedUpload prepareUpload(
      String storageKey, String contentType, long bytes, Duration lifetime) {
    PresignedPutObjectRequest signed =
        s3Presigner.presignPutObject(request ->
            request
                .signatureDuration(lifetime)
                .putObjectRequest(file ->
                    file.bucket(bucket)
                        .key(storageKey)
                        .contentType(contentType)
                        .contentLength(bytes)));
    return new PreparedUpload(
        URI.create(signed.url().toExternalForm()), storageKey, signed.expiration());
  }

  /** The start of a file, up to {@code maxBytes}, or empty if there is no such file. */
  Optional<byte[]> read(String storageKey, int maxBytes) {
    return reachingStorage(() -> {
      try (ResponseInputStream<GetObjectResponse> file =
          s3Client.getObject(request -> request.bucket(bucket).key(storageKey))) {
        byte[] contents = file.readNBytes(maxBytes);
        // Closing would first download whatever is left.
        file.abort();
        return Optional.of(contents);
      } catch (NoSuchKeyException missing) {
        return Optional.empty();
      } catch (IOException exception) {
        throw unavailable(exception);
      }
    });
  }

  void save(String storageKey, byte[] contents, String contentType) {
    reachingStorage(() ->
        s3Client.putObject(
            request ->
                request
                    .bucket(bucket)
                    .key(storageKey)
                    .contentType(contentType)
                    .cacheControl(CACHE_FOREVER),
            RequestBody.fromBytes(contents)));
  }

  /** Succeeds when there is no such file. */
  void delete(String storageKey) {
    reachingStorage(() -> s3Client.deleteObject(request -> request.bucket(bucket).key(storageKey)));
  }

  /** The keys of the files under a prefix that were stored before a time. */
  List<String> keysStoredBefore(Instant time, String prefix) {
    return reachingStorage(() ->
        s3Client
            .listObjectsV2Paginator(request -> request.bucket(bucket).prefix(prefix))
            .contents()
            .stream()
            .filter(file -> file.lastModified().isBefore(time))
            .map(S3Object::key)
            .toList());
  }

  private static <T> T reachingStorage(Supplier<T> call) {
    try {
      return call.get();
    } catch (SdkException exception) {
      throw unavailable(exception);
    }
  }

  private static StorageUnavailableException unavailable(Exception cause) {
    LOG.error("Object storage failed", cause);
    return new StorageUnavailableException(cause);
  }
}
