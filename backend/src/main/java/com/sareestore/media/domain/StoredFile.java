package com.sareestore.media.domain;

import jakarta.persistence.Embeddable;

/** Where an uploaded image is stored and what the file is like. */
@Embeddable
public record StoredFile(
    String storageKey, int width, int height, long bytes, String contentType) {}
