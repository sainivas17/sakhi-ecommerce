package com.sareestore.media.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;

/** A photo of one product colour. */
@Entity
public class ProductImage extends BaseEntity {

  private UUID variantId;

  @Embedded private StoredFile file;

  private String altText;

  /** What it shows, or null. */
  @Enumerated(EnumType.STRING)
  private ImageLabel label;

  private int sortOrder;

  @Column(name = "is_primary")
  private boolean primary;

  /** For JPA. */
  protected ProductImage() {}

  /** A new image is not the primary one. */
  public ProductImage(
      UUID variantId, StoredFile file, String altText, ImageLabel label, int sortOrder) {
    this.variantId = variantId;
    this.file = file;
    this.altText = altText;
    this.label = label;
    this.sortOrder = sortOrder;
  }

  public void makePrimary() {
    primary = true;
  }

  void makeSecondary() {
    primary = false;
  }

  void describe(String newAltText) {
    altText = newAltText;
  }

  /** Null removes the label. */
  void relabel(ImageLabel newLabel) {
    label = newLabel;
  }

  void moveTo(int position) {
    sortOrder = position;
  }

  public UUID variantId() {
    return variantId;
  }

  public StoredFile file() {
    return file;
  }

  public String altText() {
    return altText;
  }

  public ImageLabel label() {
    return label;
  }

  public int sortOrder() {
    return sortOrder;
  }

  public boolean isPrimary() {
    return primary;
  }
}
