package com.sareestore.media.domain;

/** A file that is safe to publish. The size is in pixels, as the photo is displayed. */
record CheckedPhoto(ImageFormat format, int width, int height) {}
