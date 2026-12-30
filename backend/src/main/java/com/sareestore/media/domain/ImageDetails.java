package com.sareestore.media.domain;

import java.util.UUID;

/** An image of a variant as admins manage it. The size is in pixels, as it is displayed. */
public record ImageDetails(
    UUID id,
    UUID variantId,
    String storageKey,
    String url,
    int width,
    int height,
    String altText,
    ImageLabel label,
    boolean primary) {}
