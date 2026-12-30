package com.sareestore.product.domain;

import com.sareestore.media.domain.ImageLabel;

/**
 * A new label for a photo.
 *
 * @param label null to remove it
 */
public record LabelChange(ImageLabel label) {}
