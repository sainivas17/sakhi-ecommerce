package com.sareestore.media.domain;

import jakarta.persistence.Embeddable;

/**
 * Where an uploaded image is stored and what the file is like. The size is in pixels, as the photo
 * is displayed: a photo stored on its side has its width and height swapped.
 */
@Embeddable
public record StoredFile(
    String storageKey, int width, int height, long bytes, String contentType) {}
