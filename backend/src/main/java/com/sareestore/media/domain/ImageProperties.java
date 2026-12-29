package com.sareestore.media.domain;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where stored images are served from.
 *
 * @param baseUrl the address that storage keys are added to, such as a CDN domain
 */
@Validated
@ConfigurationProperties("sareestore.images")
public record ImageProperties(@NotNull URI baseUrl) {

  String urlOf(String storageKey) {
    String base = baseUrl.toString();
    return base.endsWith("/") ? base + storageKey : base + "/" + storageKey;
  }
}
