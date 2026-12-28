package com.sareestore.product.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One saree design. Price, stock and photos belong to its colours, see {@link ProductVariant}. */
@Entity
public class Product extends BaseEntity {

  private String code;

  private String slug;

  private String name;

  private String description;

  private UUID categoryId;

  private UUID fabricId;

  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(name = "product_term", joinColumns = @JoinColumn(name = "product_id"))
  @Column(name = "term_id")
  private Set<UUID> occasionIds;

  private BigDecimal lengthMeters;

  private boolean hasBlousePiece;

  private String careInstructions;

  @Enumerated(EnumType.STRING)
  private Visibility visibility;

  @Column(name = "is_featured")
  private boolean featured;

  private Instant publishedAt;

  private Instant soldOutAt;

  private String internalNotes;

  @Version private long version;

  /** For JPA. */
  protected Product() {}

  /** A new product is a draft. */
  public Product(String code, String slug, ProductDetails details) {
    this.code = code;
    this.slug = slug;
    this.visibility = Visibility.DRAFT;
    this.occasionIds = new HashSet<>();
    apply(details);
  }

  public void updateDetails(ProductDetails details) {
    apply(details);
  }

  private void apply(ProductDetails details) {
    name = details.name();
    description = details.description();
    categoryId = details.categoryId();
    fabricId = details.fabricId();
    // Not clear(): that marks an unchanged set as changed and raises the version for nothing.
    occasionIds.retainAll(details.occasionIds());
    occasionIds.addAll(details.occasionIds());
    lengthMeters = details.lengthMeters();
    hasBlousePiece = details.hasBlousePiece();
    careInstructions = details.careInstructions();
    internalNotes = details.internalNotes();
    featured = details.featured();
  }

  public Set<UUID> occasionIds() {
    return Set.copyOf(occasionIds);
  }

  public String code() {
    return code;
  }

  public String slug() {
    return slug;
  }

  public String name() {
    return name;
  }

  public String description() {
    return description;
  }

  public UUID categoryId() {
    return categoryId;
  }

  public UUID fabricId() {
    return fabricId;
  }

  public BigDecimal lengthMeters() {
    return lengthMeters;
  }

  public boolean hasBlousePiece() {
    return hasBlousePiece;
  }

  public String careInstructions() {
    return careInstructions;
  }

  public Visibility visibility() {
    return visibility;
  }

  public boolean isFeatured() {
    return featured;
  }

  public Instant publishedAt() {
    return publishedAt;
  }

  public Instant soldOutAt() {
    return soldOutAt;
  }

  public String internalNotes() {
    return internalNotes;
  }

  public long version() {
    return version;
  }
}
