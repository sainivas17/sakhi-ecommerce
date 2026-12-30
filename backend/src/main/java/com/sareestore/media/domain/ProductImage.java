package com.sareestore.media.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import java.util.UUID;

/** A photo of one product colour. */
@Entity
public class ProductImage extends BaseEntity {

  private UUID variantId;

  @Embedded private StoredFile file;

  private String altText;

  private int sortOrder;

  @Column(name = "is_primary")
  private boolean primary;

  /** For JPA. */
  protected ProductImage() {}

  /** A new image is not the primary one. */
  public ProductImage(UUID variantId, StoredFile file, String altText, int sortOrder) {
    this.variantId = variantId;
    this.file = file;
    this.altText = altText;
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

  public int sortOrder() {
    return sortOrder;
  }

  public boolean isPrimary() {
    return primary;
  }
}
