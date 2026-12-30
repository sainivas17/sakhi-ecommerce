package com.sareestore.media.domain;

/** A photo of a variant as shoppers see it. */
public record Photo(String url, int width, int height, String altText, ImageLabel label) {}
