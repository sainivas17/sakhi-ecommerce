package com.sareestore.media.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The S3-compatible object storage (SPEC §13).
 *
 * @param endpoint its address, which admins' browsers must be able to reach too
 */
@Validated
@ConfigurationProperties("sareestore.storage")
public record StorageProperties(
    @NotNull URI endpoint,
    @NotBlank String region,
    @NotBlank String bucket,
    @NotBlank String accessKey,
    @NotBlank String secretKey) {

  /** Leaves the keys out. */
  @Override
  public String toString() {
    return "StorageProperties[endpoint=%s, bucket=%s, keys hidden]".formatted(endpoint, bucket);
  }
}
